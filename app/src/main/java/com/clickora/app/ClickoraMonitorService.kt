package com.clickora.app
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.widget.Toast
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

class ClickoraMonitorService:Service(){
 private val job=SupervisorJob()
 private val scope=CoroutineScope(job+Dispatchers.IO)
 private val activeButtons=ConcurrentHashMap<String,String>()
 private val lastClickAt=ConcurrentHashMap<String,Long>()
 private var monitorJob:Job?=null
 override fun onBind(intent:Intent?):IBinder?=null
 override fun onCreate(){super.onCreate();createChannel()}
 override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
  if(intent?.action==ACTION_STOP){stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();return START_NOT_STICKY}
  val notification=buildNotification("Подключаем Telegram и запускаем мониторинг")
  if(Build.VERSION.SDK_INT>=34)startForeground(NOTIFICATION_ID,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(NOTIFICATION_ID,notification)
  TelegramRuntime.start(applicationContext)
  if(monitorJob?.isActive!=true)monitorJob=scope.launch{
   launch {
    TelegramRuntime.incomingMessages.collect{message->
     try{processMessage(message,true)}
     catch(e:Exception){recordStatus("Ошибка обработки нового сообщения: "+(e.message?:"неизвестно"));updateNotification("Ошибка обработки сообщения")}
    }
   }
   // Проверяем закреплённое сообщение сразу и затем каждые 30 секунд.
   while(isActive){
    try{
     for(scenario in loadScenarios()){
      if(!scenario.optBoolean("enabled",false))continue
      val targetId=scenario.optLong("targetMessageId",0L)
      if(targetId<=0L)continue
      val account=scenario.optString("accountId","primary")
      val chatId=scenario.optLong("chatId",0L)
      val pinned=TelegramRuntime.getChatMessage(account,chatId,targetId)?:continue
      processMessage(pinned,false)
     }
    }catch(e:Exception){recordStatus("Проверка закреплённого сообщения: "+(e.message?:"ошибка"))}
    delay(30_000L)
   }
  }
  return START_STICKY
 }
 private suspend fun processMessage(message:ChatMessage,isNewMessage:Boolean){
  if(message.outgoing)return
  // Каждый включённый шаблон обрабатывается в отдельной coroutine:
  // задержка одного шаблона не блокирует второй.
  coroutineScope {
   loadScenarios().filter{it.optBoolean("enabled",false)}.forEach { scenario ->
    launch { processScenario(message,isNewMessage,scenario) }
   }
  }
 }

 private suspend fun processScenario(message:ChatMessage,isNewMessage:Boolean,scenario:JSONObject){
  val account=scenario.optString("accountId","primary")
  val chatId=scenario.optLong("chatId",0L)
  if(account!=message.accountId||chatId!=message.chatId)return
  val triggerMode=scenario.optString("triggerMode","matching")
  if(triggerMode=="new_only"&&!isNewMessage)return
  val targetMessageId=scenario.optLong("targetMessageId",0L)
  if(triggerMode!="new_only"&&targetMessageId>0L&&message.messageId!=targetMessageId)return
  val messageNeedle=scenario.optString("messageText","").trim()
  if(triggerMode!="new_only"&&messageNeedle.isNotBlank()&&!matches(message.text,messageNeedle,scenario))return

  val buttonNeedle=scenario.optString("buttonText","").trim()
  if(buttonNeedle.isBlank())return
  val exact=scenario.optBoolean("exactButton",true)
  val sensitive=scenario.optBoolean("caseSensitive",false)
  val id=scenario.optString("id",account+":"+chatId+":"+buttonNeedle)
  val messageKey=id+":"+message.messageId
  val resolved=TelegramRuntime.getMessage(account,chatId,message.messageId)
  if(resolved==null){recordStatus("Сообщение пока недоступно в TDLib; ожидаю обновление");return}
  val candidates=TelegramRuntime.callbackButtons(account,resolved).filter{
   if(exact)it.buttonText.equals(buttonNeedle,!sensitive) else contains(it.buttonText,buttonNeedle,sensitive)
  }
  if(candidates.isEmpty()){
   // Запоминаем отсутствие кнопки: если Telegram добавит её снова в это же
   // сообщение, следующий UpdateMessageReplyMarkup разрешит новое нажатие.
   activeButtons.remove(messageKey)
   return
  }
  val button=candidates.first()
  val fingerprint=button.buttonText+":"+button.payload.contentHashCode()
  if(activeButtons.putIfAbsent(messageKey,fingerprint)==fingerprint)return
  if(activeButtons[messageKey]!=fingerprint)return

  val cooldown=scenario.optLong("cooldownMs",0L).coerceIn(0L,3600000L)
  val now=System.currentTimeMillis()
  if(cooldown>0L&&now-(lastClickAt[id]?:0L)<cooldown)return
  val delayMs=scenario.optLong("delayMs",0L).coerceIn(0L,30000L)
  if(delayMs>0L)delay(delayMs)
  try{
   TelegramRuntime.clickCallback(button)
   val stats=getSharedPreferences("clickora_monitor_stats",Context.MODE_PRIVATE)
   stats.edit().putInt("clicks_"+id,stats.getInt("clicks_"+id,0)+1)
    .putInt("total_clicks",stats.getInt("total_clicks",0)+1)
    .putString("last_status","Callback нажата: "+button.buttonText).apply()
   lastClickAt[id]=System.currentTimeMillis()
   val event="✓ Кнопка нажата: "+button.buttonText
   recordStatus(event)
   appendImportantEvent(event)
   Toast.makeText(applicationContext,event,Toast.LENGTH_SHORT).show()
   updateNotification("Callback нажата: "+button.buttonText)
  }catch(e:Exception){
   activeButtons.remove(messageKey,fingerprint)
   val event="✕ Не удалось нажать «"+button.buttonText+"»: "+(e.message?:"ошибка")
   recordStatus(event)
   appendImportantEvent(event)
   Toast.makeText(applicationContext,event,Toast.LENGTH_SHORT).show()
   updateNotification("Ошибка callback")
  }
 }

 private fun recordStatus(value:String){getSharedPreferences("clickora_monitor_stats",Context.MODE_PRIVATE).edit().putString("last_status",value).apply()}
  private fun appendImportantEvent(value:String){val prefs=getSharedPreferences("clickora_monitor_stats",Context.MODE_PRIVATE);val events=try{org.json.JSONArray(prefs.getString("important_events","[]")?:"[]")}catch(_:Exception){org.json.JSONArray()};events.put(org.json.JSONObject().put("time",System.currentTimeMillis()).put("text",value));while(events.length()>50)events.remove(0);prefs.edit().putString("important_events",events.toString()).apply()}
 private fun loadScenarios():List<JSONObject>{
  val raw=getSharedPreferences("clickora_monitor",Context.MODE_PRIVATE).getString("scenarios","[]")?:"[]"
  return try{val a=org.json.JSONArray(raw);(0 until a.length()).map{a.getJSONObject(it)}}catch(_:Exception){emptyList()}
 }
 private fun matches(value:String,needle:String,s:JSONObject):Boolean{
  if(needle.isBlank())return false
  val sensitive=s.optBoolean("caseSensitive",false)
  return when(s.optString("matchMode","contains")){
   "exact"->value.equals(needle,!sensitive)
   "regex"->try{Regex(needle,if(sensitive)emptySet() else setOf(RegexOption.IGNORE_CASE)).containsMatchIn(value)}catch(_:Exception){false}
   else->contains(value,needle,sensitive)
  }
 }
 private fun contains(a:String,b:String,sensitive:Boolean)=if(sensitive)a.contains(b) else a.contains(b,true)
 private fun createChannel(){
  if(Build.VERSION.SDK_INT>=26)getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL_ID,"Clickora мониторинг",NotificationManager.IMPORTANCE_LOW).apply{description="Состояние фонового мониторинга Telegram"})
 }
 private fun buildNotification(text:String):Notification{
  val open=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  val stop=PendingIntent.getService(this,1,Intent(this,ClickoraMonitorService::class.java).setAction(ACTION_STOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  return NotificationCompat.Builder(this,CHANNEL_ID).setSmallIcon(android.R.drawable.stat_notify_sync).setContentTitle("Clickora активна").setContentText(text).setContentIntent(open).setOngoing(true).addAction(0,"Остановить",stop).setCategory(NotificationCompat.CATEGORY_SERVICE).build()
 }
 private fun updateNotification(text:String){getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID,buildNotification(text))}
 override fun onDestroy(){monitorJob?.cancel();job.cancel();super.onDestroy()}
 companion object{
  const val ACTION_START="com.clickora.app.MONITOR_START"
  const val ACTION_STOP="com.clickora.app.MONITOR_STOP"
  private const val CHANNEL_ID="clickora_monitor"
  private const val NOTIFICATION_ID=4021
  fun start(context:Context){val i=Intent(context,ClickoraMonitorService::class.java).setAction(ACTION_START);if(Build.VERSION.SDK_INT>=26)context.startForegroundService(i) else context.startService(i)}
  fun stop(context:Context){context.startService(Intent(context,ClickoraMonitorService::class.java).setAction(ACTION_STOP))}
 }
}

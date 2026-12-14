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
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

class ClickoraMonitorService:Service(){
 private val job=SupervisorJob()
 private val scope=CoroutineScope(job+Dispatchers.IO)
 private val clicked=ConcurrentHashMap.newKeySet<String>()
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
     try{processMessage(message)}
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
      processMessage(pinned)
     }
    }catch(e:Exception){recordStatus("Проверка закреплённого сообщения: "+(e.message?:"ошибка"))}
    delay(30_000L)
   }
  }
  return START_STICKY
 }
 private suspend fun processMessage(message:ChatMessage){
  if(message.outgoing)return
  for(scenario in loadScenarios()){
   if(!scenario.optBoolean("enabled",false))continue
   val account=scenario.optString("accountId","primary");val chatId=scenario.optLong("chatId",0L)
   if(account!=message.accountId||chatId!=message.chatId)continue
   val targetMessageId=scenario.optLong("targetMessageId",0L)
   if(targetMessageId>0L&&message.messageId!=targetMessageId)continue
   val messageNeedle=scenario.optString("messageText","").trim()
   if(messageNeedle.isNotBlank()&&!matches(message.text,messageNeedle,scenario))continue
   val buttonNeedle=scenario.optString("buttonText","");if(buttonNeedle.isBlank())continue;val exact=scenario.optBoolean("exactButton",true);val sensitive=scenario.optBoolean("caseSensitive",false)
   val maxClicks=scenario.optInt("maxClicks",1000).coerceIn(0,100000);val id=scenario.optString("id",account+":"+chatId+":"+buttonNeedle)
   val stats=getSharedPreferences("clickora_monitor_stats",Context.MODE_PRIVATE);val clickCount=stats.getInt("clicks_"+id,0)
   if(maxClicks>0&&clickCount>=maxClicks)continue
   val key=id+":"+message.messageId
   if(scenario.optBoolean("clickOnce",true)&&clicked.contains(key))continue
   var resolved=TelegramRuntime.getMessage(account,chatId,message.messageId)
   repeat(4){if(resolved==null){delay(250);resolved=TelegramRuntime.getMessage(account,chatId,message.messageId)}}
   val m=resolved
   if(m==null){recordStatus("Сообщение пока недоступно в TDLib; событие будет обработано при следующем обновлении");continue}
   val candidates=TelegramRuntime.callbackButtons(account,m).filter{if(exact)it.buttonText.equals(buttonNeedle,!sensitive) else contains(it.buttonText,buttonNeedle,sensitive)}
   if(candidates.isEmpty()){recordStatus("Совпало сообщение, но callback «"+buttonNeedle+"» не найден");continue}
   val cooldown=scenario.optLong("cooldownMs",0L).coerceIn(0L,3600000L);val now=System.currentTimeMillis()
   if(cooldown>0L&&now-(lastClickAt[id]?:0L)<cooldown)continue
   if(scenario.optBoolean("clickOnce",true)&&!clicked.add(key))continue
   val delayMs=scenario.optLong("delayMs",0L).coerceIn(0L,30000L);if(delayMs>0)delay(delayMs)
   try{
    val firstButton=candidates.first()
    var baselineIds=TelegramRuntime.recentMessages(account,chatId,40).map{it.id}.toSet()
    val result=TelegramRuntime.clickCallback(firstButton)
    var lastMessageId=m.id
    var successfulClicks=1
    recordStatus("Шаг 1/"+(1+(scenario.optJSONArray("sequence")?.length()?:0))+": "+firstButton.buttonText+" · "+result)
    val steps=scenario.optJSONArray("sequence")
    if(steps!=null){
     for(stepIndex in 0 until steps.length()){
      val step=steps.optJSONObject(stepIndex)?:continue
      val nextButton=step.optString("buttonText","").trim()
      if(nextButton.isBlank())continue
      val pause=step.optLong("delayMs",500L).coerceIn(0L,30000L);if(pause>0)delay(pause)
      val timeout=step.optLong("timeoutMs",30000L).coerceIn(1000L,120000L)
      val next=waitForSequenceButton(account,chatId,lastMessageId,nextButton,step.optString("messageMode","either"),timeout,baselineIds)
      if(next==null){
       if(scenario.optBoolean("clickOnce",true)&&scenario.optLong("targetMessageId",0L)<=0L)clicked.remove(key)
       recordStatus("Цепочка остановлена: шаг "+(stepIndex+2)+" — кнопка «"+nextButton+"» не найдена; первое нажатие не будет повторено")
       updateNotification("Ожидание кнопки: "+nextButton)
       return
      }
      val baselineBeforeClick=TelegramRuntime.recentMessages(account,chatId,40).map{it.id}.toSet()
      val stepResult=TelegramRuntime.clickCallback(next)
      successfulClicks++
      lastMessageId=next.messageId
      baselineIds=baselineBeforeClick
      recordStatus("Шаг "+(stepIndex+2)+"/"+(steps.length()+1)+": "+next.buttonText+" · "+stepResult)
     }
    }
    val finalMessage=scenario.optString("finalMessage","").trim()
    if(finalMessage.isNotBlank()){
     TelegramRuntime.sendText(chatId,finalMessage,account)
     recordStatus("Все кнопки нажаты. Финальное сообщение отправлено.")
    }
    val newCount=clickCount+successfulClicks;val total=stats.getInt("total_clicks",0)+successfulClicks
    stats.edit().putInt("clicks_"+id,newCount).putInt("total_clicks",total).putString("last_status","Цепочка успешно завершена · "+firstButton.buttonText).apply()
    lastClickAt[id]=System.currentTimeMillis();recordStatus("Цепочка успешно завершена");updateNotification("Цепочка завершена")
   }catch(e:Exception){if(scenario.optBoolean("clickOnce",true))clicked.remove(key);recordStatus("Ошибка цепочки: "+(e.message?:"неизвестно"));updateNotification("Ошибка цепочки: "+(e.message?.take(90)?:"неизвестно"))}
  }
 }
 private suspend fun waitForSequenceButton(account:String,chatId:Long,previousMessageId:Long,needle:String,mode:String,timeoutMs:Long,baselineIds:Set<Long>):CallbackButtonInfo?{
  val deadline=System.currentTimeMillis()+timeoutMs
  val normalizedMode=if(mode=="same"||mode=="new")mode else "either"
  while(System.currentTimeMillis()<deadline){
   if(normalizedMode=="same"||normalizedMode=="either"){
    val same=TelegramRuntime.getMessage(account,chatId,previousMessageId)
    if(same!=null){
     val match=TelegramRuntime.callbackButtons(account,same).firstOrNull{it.buttonText.contains(needle,true)}
     if(match!=null)return match
    }
   }
   if(normalizedMode=="new"||normalizedMode=="either"){
    val messages=TelegramRuntime.recentMessages(account,chatId,40)
    for(message in messages.asReversed()){
     if(message.id in baselineIds)continue
     val match=TelegramRuntime.callbackButtons(account,message).firstOrNull{it.buttonText.contains(needle,true)}
     if(match!=null)return match
    }
   }
   delay(350)
  }
  return null
 }
 private fun recordStatus(value:String){getSharedPreferences("clickora_monitor_stats",Context.MODE_PRIVATE).edit().putString("last_status",value).apply()}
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

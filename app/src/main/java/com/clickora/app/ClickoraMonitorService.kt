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
 private val clickCounts=ConcurrentHashMap<String,Int>()
 private val lastClickAt=ConcurrentHashMap<String,Long>()
 private var monitorJob:Job?=null
 override fun onBind(intent:Intent?):IBinder?=null
 override fun onCreate(){super.onCreate();createChannel()}
 override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
  if(intent?.action==ACTION_STOP){stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();return START_NOT_STICKY}
  val notification=buildNotification("Подключаем Telegram и запускаем мониторинг")
  if(Build.VERSION.SDK_INT>=34)startForeground(NOTIFICATION_ID,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(NOTIFICATION_ID,notification)
  TelegramRuntime.start(applicationContext)
  if(monitorJob?.isActive!=true)monitorJob=scope.launch{TelegramRuntime.incomingMessages.collect{message->processMessage(message)}}
  scope.launch{
   delay(1500)
   for(scenario in loadScenarios()){
    try{
     if(!scenario.optBoolean("enabled",false))continue
     val account=scenario.optString("accountId","primary");val chatId=scenario.optLong("chatId",0L)
     if(!TelegramRuntime.awaitReady(account,30000)){recordStatus("Telegram аккаунт "+account+" ещё не авторизован");continue}
     TelegramRuntime.recentMessages(account,chatId,30).forEach{m->if(!m.isOutgoing)processMessage(ChatMessage(account,m.chatId,m.id,messageTextForScan(m),m.isOutgoing,m.date,emptyList()))}
    }catch(e:Exception){recordStatus("История не проверена: "+(e.message?:"ошибка"))}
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
   if(!matches(message.text,scenario.optString("messageText",""),scenario))continue
   val buttonNeedle=scenario.optString("buttonText","");val exact=scenario.optBoolean("exactButton",true);val sensitive=scenario.optBoolean("caseSensitive",false)
   val maxClicks=scenario.optInt("maxClicks",1).coerceIn(1,1000);val id=scenario.optString("id",account+":"+chatId+":"+buttonNeedle)
   val economy=getSharedPreferences("clickora_economy",Context.MODE_PRIVATE);val clickCount=economy.getInt("clicks_"+id,0)
   if(clickCount>=maxClicks)continue
   val key=id+":"+message.messageId
   if(scenario.optBoolean("clickOnce",true)&&clicked.contains(key))continue
   val m=TelegramRuntime.getMessage(account,chatId,message.messageId)
   if(m==null){recordStatus("Сообщение не найдено в TDLib");continue}
   val candidates=TelegramRuntime.callbackButtons(account,m).filter{if(exact)it.buttonText.equals(buttonNeedle,!sensitive) else contains(it.buttonText,buttonNeedle,sensitive)}
   if(candidates.isEmpty()){recordStatus("Совпало сообщение, но callback «"+buttonNeedle+"» не найден");continue}
   val cooldown=scenario.optLong("cooldownMs",0L).coerceIn(0L,3600000L);val now=System.currentTimeMillis()
   if(cooldown>0L&&now-(lastClickAt[id]?:0L)<cooldown)continue
   if(scenario.optBoolean("clickOnce",true)&&!clicked.add(key))continue
   val delayMs=scenario.optLong("delayMs",0L).coerceIn(0L,30000L);if(delayMs>0)delay(delayMs)
   try{
    val result=TelegramRuntime.clickCallback(candidates.first())
    val newCount=clickCount+1;val total=economy.getInt("total_clicks",0)+1;var balance=economy.getInt("balance",0)
    if(total%10==0)balance+=10
    economy.edit().putInt("clicks_"+id,newCount).putInt("total_clicks",total).putInt("balance",balance).putString("last_status","Успешно: "+candidates.first().buttonText+" · "+result).apply()
    lastClickAt[id]=System.currentTimeMillis();recordStatus("Callback «"+candidates.first().buttonText+"»: "+result);updateNotification("Нажато: "+candidates.first().buttonText)
   }catch(e:Exception){if(scenario.optBoolean("clickOnce",true))clicked.remove(key);recordStatus("Ошибка callback: "+(e.message?:"неизвестно"));updateNotification("Ошибка callback: "+(e.message?.take(90)?:"неизвестно"))}
  }
 }
 private fun recordStatus(value:String){getSharedPreferences("clickora_economy",Context.MODE_PRIVATE).edit().putString("last_status",value).apply()}
 private fun messageTextForScan(m:org.drinkless.tdlib.TdApi.Message):String=when(val c=m.content){is org.drinkless.tdlib.TdApi.MessageText->c.text.text;is org.drinkless.tdlib.TdApi.MessagePhoto->c.caption.text;is org.drinkless.tdlib.TdApi.MessageVideo->c.caption.text;is org.drinkless.tdlib.TdApi.MessageDocument->c.caption.text;else->""}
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

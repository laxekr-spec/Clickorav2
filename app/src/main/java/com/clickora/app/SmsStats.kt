package com.clickora.app
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.app.NotificationChannel
import android.app.NotificationManager
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.util.Calendar

data class SmsStatsSnapshot(
 val sent:Int=0,val delivered:Int=0,val failed:Int=0,val unknown:Int=0,val threads:Int=0,
 val todaySent:Int=0,val todayDelivered:Int=0,val todayFailed:Int=0,val todayUnknown:Int=0,val todayThreads:Int=0,
 val accessError:String?=null,val diagnostic:String?=null
)
object SmsStatsReader{
 fun read(context:Context):SmsStatsSnapshot{
  val start=Calendar.getInstance().apply{set(Calendar.HOUR_OF_DAY,0);set(Calendar.MINUTE,0);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)}.timeInMillis
  var sent=0;var delivered=0;var failed=0;var unknown=0;var todaySent=0;var todayDelivered=0;var todayFailed=0;var todayUnknown=0
  var totalRows=0;var sentTypeRows=0;var failedTypeRows=0;var inboxRows=0;var otherTypeRows=0;var latestSentAt=0L
  val allThreads=HashSet<Long>();val todayThreads=HashSet<Long>()
  return try{
   val projection=arrayOf(Telephony.Sms.TYPE,Telephony.Sms.DATE,Telephony.Sms.THREAD_ID,Telephony.Sms.STATUS)
   val cursor=context.contentResolver.query(Telephony.Sms.CONTENT_URI,projection,null,null,Telephony.Sms.DATE+" DESC")
     ?: return SmsStatsSnapshot(accessError="Android вернул пустой курсор системной SMS-базы (query() == null).")
   cursor.use{
    val typeCol=it.getColumnIndexOrThrow(Telephony.Sms.TYPE)
    val dateCol=it.getColumnIndexOrThrow(Telephony.Sms.DATE)
    val threadCol=it.getColumnIndexOrThrow(Telephony.Sms.THREAD_ID)
    val statusCol=it.getColumnIndexOrThrow(Telephony.Sms.STATUS)
    while(it.moveToNext()){
     totalRows++
     val type=it.getInt(typeCol);val date=it.getLong(dateCol);val thread=it.getLong(threadCol);val status=it.getInt(statusCol)
     when(type){
      Telephony.Sms.MESSAGE_TYPE_SENT->{
       sentTypeRows++;if(date>latestSentAt)latestSentAt=date
       if(thread>=0)allThreads.add(thread)
       val isToday=date>=start
       if(isToday&&thread>=0)todayThreads.add(thread)
       if(status==Telephony.Sms.STATUS_FAILED){failed++;if(isToday)todayFailed++}
       else{
        sent++;if(isToday)todaySent++
        if(status==Telephony.Sms.STATUS_COMPLETE){delivered++;if(isToday)todayDelivered++}
        else{unknown++;if(isToday)todayUnknown++}
       }
      }
      Telephony.Sms.MESSAGE_TYPE_FAILED->{
       failedTypeRows++;if(thread>=0)allThreads.add(thread)
       val isToday=date>=start
       if(isToday&&thread>=0)todayThreads.add(thread)
       failed++;if(isToday)todayFailed++
      }
      Telephony.Sms.MESSAGE_TYPE_INBOX->inboxRows++
      else->otherTypeRows++
     }
    }
   }
   val diagnostic="Записей в базе: $totalRows; SENT: $sentTypeRows; FAILED: $failedTypeRows; INBOX: $inboxRows; прочих типов: $otherTypeRows; последняя отправка (Unix ms): $latestSentAt. Читаются только тип, дата, статус и ID диалога."
   SmsStatsSnapshot(sent,delivered,failed,unknown,allThreads.size,todaySent,todayDelivered,todayFailed,todayUnknown,todayThreads.size,diagnostic=diagnostic)
  }catch(e:SecurityException){
   SmsStatsSnapshot(accessError="Android не предоставил Clickora доступ к SMS: ${e.message?: "доступ запрещён"}")
  }catch(e:Exception){
   SmsStatsSnapshot(accessError="Не удалось прочитать системную SMS-базу: ${e.message?:e.javaClass.simpleName}")
  }
 }
 fun observe(context:Context,onChanged:()->Unit):ContentObserver{
  val observer=object:ContentObserver(Handler(Looper.getMainLooper())){
   override fun onChange(selfChange:Boolean){onChanged()}
   override fun onChange(selfChange:Boolean,uri:android.net.Uri?){onChanged()}
  }
  context.contentResolver.registerContentObserver(Telephony.Sms.CONTENT_URI,true,observer)
  return observer
 }
 fun stopObserve(context:Context,observer:ContentObserver){try{context.contentResolver.unregisterContentObserver(observer)}catch(_:Exception){}}
}
object SmsReportScheduler{
 private const val PREFS="clickora_sms_report"
 fun schedule(context:Context,hour:Int,minute:Int){
  context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit().putInt("hour",hour).putInt("minute",minute).putBoolean("enabled",true).apply()
  scheduleNext(context,hour,minute)
 }
 fun scheduleNext(context:Context,hour:Int,minute:Int){
  val alarm=context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
  val intent=PendingIntent.getBroadcast(context,7104,Intent(context,SmsDailyReportReceiver::class.java),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  val next=Calendar.getInstance().apply{set(Calendar.HOUR_OF_DAY,hour);set(Calendar.MINUTE,minute);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0);if(timeInMillis<=System.currentTimeMillis())add(Calendar.DAY_OF_YEAR,1)}
  alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.timeInMillis,intent)
 }
}
class SmsDailyReportReceiver:BroadcastReceiver(){
 override fun onReceive(context:Context,intent:Intent?){
  val prefs=context.getSharedPreferences("clickora_sms_report",Context.MODE_PRIVATE)
  if(!prefs.getBoolean("enabled",false))return
  val pending=goAsync()
  Thread{
   try{
    val s=SmsStatsReader.read(context)
    val report=if(s.accessError!=null)"Ежедневный отчёт Google SMS недоступен: ${s.accessError}" else
     "Автостатистика SMS за день: отправлено ${s.todaySent}, подтверждено статусом сети ${s.todayDelivered}, ошибок ${s.todayFailed}, без отчёта о доставке ${s.todayUnknown}, диалогов ${s.todayThreads}. RCS не включён."
    prefs.edit().putString("last_report",report).putLong("last_report_at",System.currentTimeMillis()).apply()
    val manager=context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    if(Build.VERSION.SDK_INT>=26)manager.createNotificationChannel(NotificationChannel("clickora_sms_daily","Отчёты Google SMS",NotificationManager.IMPORTANCE_DEFAULT))
    val notification=NotificationCompat.Builder(context,"clickora_sms_daily").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Ежедневный отчёт Clickora").setContentText(report).setStyle(NotificationCompat.BigTextStyle().bigText(report)).setAutoCancel(true).build()
    try{NotificationManagerCompat.from(context).notify(7104,notification)}catch(_:SecurityException){}
    SmsReportScheduler.scheduleNext(context,prefs.getInt("hour",20),prefs.getInt("minute",0))
   }finally{pending.finish()}
  }.start()
 }
}
class SmsReportBootReceiver:BroadcastReceiver(){
 override fun onReceive(context:Context,intent:Intent?){
  if(intent?.action!=Intent.ACTION_BOOT_COMPLETED)return
  val prefs=context.getSharedPreferences("clickora_sms_report",Context.MODE_PRIVATE)
  if(prefs.getBoolean("enabled",false))SmsReportScheduler.scheduleNext(context,prefs.getInt("hour",20),prefs.getInt("minute",0))
 }
}

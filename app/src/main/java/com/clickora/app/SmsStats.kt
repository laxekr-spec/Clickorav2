package com.clickora.app
import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.provider.Telephony
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import java.util.Calendar

data class SmsStatsSnapshot(val sent:Int=0,val delivered:Int=0,val failed:Int=0,val unknown:Int=0,val threads:Int=0,val todaySent:Int=0,val todayDelivered:Int=0,val todayFailed:Int=0,val todayUnknown:Int=0,val todayThreads:Int=0)
object SmsStatsReader{
 fun read(context:Context):SmsStatsSnapshot{
  if(context.checkSelfPermission(Manifest.permission.READ_SMS)!=PackageManager.PERMISSION_GRANTED)return SmsStatsSnapshot()
  var sent=0;var delivered=0;var failed=0;var unknown=0;val threads=HashSet<Long>()
  var todaySent=0;var todayDelivered=0;var todayFailed=0;var todayUnknown=0;val todayThreads=HashSet<Long>()
  val start=Calendar.getInstance().apply{set(Calendar.HOUR_OF_DAY,0);set(Calendar.MINUTE,0);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)}.timeInMillis
  var cursor:Cursor?=null
  try{
   cursor=context.contentResolver.query(Telephony.Sms.CONTENT_URI,arrayOf(Telephony.Sms.TYPE,Telephony.Sms.STATUS,Telephony.Sms.DATE,Telephony.Sms.THREAD_ID),"${Telephony.Sms.TYPE}=?",arrayOf(Telephony.Sms.MESSAGE_TYPE_SENT.toString()),null)
   cursor?.use{c->
    val type=c.getColumnIndex(Telephony.Sms.TYPE);val status=c.getColumnIndex(Telephony.Sms.STATUS);val date=c.getColumnIndex(Telephony.Sms.DATE);val thread=c.getColumnIndex(Telephony.Sms.THREAD_ID)
    while(c.moveToNext()){
     if(type<0||c.getInt(type)!=Telephony.Sms.MESSAGE_TYPE_SENT)continue
     sent++;if(thread>=0)threads.add(c.getLong(thread))
     val state=if(status>=0)c.getInt(status) else -1
     val timestamp=if(date>=0)c.getLong(date) else 0L
     when(state){0->delivered++;64->failed++;else->unknown++}
     if(timestamp>=start){todaySent++;if(thread>=0)todayThreads.add(c.getLong(thread));when(state){0->todayDelivered++;64->todayFailed++;else->todayUnknown++}}
    }
   }
  }catch(_:SecurityException){}catch(_:Exception){}
  return SmsStatsSnapshot(sent,delivered,failed,unknown,threads.size,todaySent,todayDelivered,todayFailed,todayUnknown,todayThreads.size)
 }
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
  val stats=SmsStatsReader.read(context)
  val report="SMS за день: отправлено ${stats.todaySent}, подтверждено доставленными ${stats.todayDelivered}, ошибок отправки ${stats.todayFailed}, без отчёта ${stats.todayUnknown}. Диалогов с отправкой: ${stats.todayThreads}."
  prefs.edit().putString("last_report",report).putLong("last_report_at",System.currentTimeMillis()).apply()
  val manager=context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
  if(Build.VERSION.SDK_INT>=26)manager.createNotificationChannel(NotificationChannel("clickora_sms_daily","Отчёты Google SMS",NotificationManager.IMPORTANCE_DEFAULT))
  val notification=NotificationCompat.Builder(context,"clickora_sms_daily").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Ежедневный отчёт Clickora").setContentText(report).setStyle(NotificationCompat.BigTextStyle().bigText(report)).setAutoCancel(true).build()
  try{NotificationManagerCompat.from(context).notify(7104,notification)}catch(_:SecurityException){}
  SmsReportScheduler.scheduleNext(context,prefs.getInt("hour",20),prefs.getInt("minute",0))
 }
}

class SmsReportBootReceiver:BroadcastReceiver(){
 override fun onReceive(context:Context,intent:Intent?){
  if(intent?.action!=Intent.ACTION_BOOT_COMPLETED)return
  val prefs=context.getSharedPreferences("clickora_sms_report",Context.MODE_PRIVATE)
  if(prefs.getBoolean("enabled",false))SmsReportScheduler.scheduleNext(context,prefs.getInt("hour",20),prefs.getInt("minute",0))
 }
}

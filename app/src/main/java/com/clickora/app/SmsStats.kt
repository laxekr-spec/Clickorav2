package com.clickora.app
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.util.Calendar

data class SmsStatsSnapshot(
 val sent:Int=0,val delivered:Int=0,val failed:Int=0,val unknown:Int=0,val threads:Int=0,
 val todaySent:Int=0,val todayDelivered:Int=0,val todayFailed:Int=0,val todayUnknown:Int=0,val todayThreads:Int=0
)
object SmsStatsReader{
 private const val PREFS="clickora_sms_manual_stats"
 fun read(context:Context):SmsStatsSnapshot{
  val p=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE)
  return SmsStatsSnapshot(
   p.getInt("sent",0),p.getInt("delivered",0),p.getInt("failed",0),p.getInt("unknown",0),p.getInt("threads",0),
   p.getInt("today_sent",0),p.getInt("today_delivered",0),p.getInt("today_failed",0),p.getInt("today_unknown",0),p.getInt("today_threads",0)
  )
 }
 fun save(context:Context,s:SmsStatsSnapshot){
  context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit()
   .putInt("sent",s.sent).putInt("delivered",s.delivered).putInt("failed",s.failed).putInt("unknown",s.unknown).putInt("threads",s.threads)
   .putInt("today_sent",s.todaySent).putInt("today_delivered",s.todayDelivered).putInt("today_failed",s.todayFailed).putInt("today_unknown",s.todayUnknown).putInt("today_threads",s.todayThreads).apply()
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
  val s=SmsStatsReader.read(context)
  val report="Google Messages (введённая статистика) за день: отправлено "+s.todaySent+", доставлено "+s.todayDelivered+", ошибок "+s.todayFailed+", без отчёта "+s.todayUnknown+", диалогов "+s.todayThreads+"."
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

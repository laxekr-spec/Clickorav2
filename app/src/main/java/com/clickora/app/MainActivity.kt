package com.clickora.app
import android.os.Bundle
import android.os.Build
import android.app.TimePickerDialog
import android.app.DatePickerDialog
import android.net.Uri
import android.provider.Settings
import androidx.compose.ui.platform.LocalContext
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import coil.compose.AsyncImage
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.LocalDate

private val Purple=Color(0xFF7950E8)
private val Neon=Color(0xFFC084FC)
private val Muted=Color(0xFFA0A3B8)
private data class Palette(val bg:Color,val panel:Color,val panel2:Color,val accent:Color,val glow:Color,val fg:Color)
private fun palette(key:String):Palette {
 return when(key) {
  "winter" -> Palette(Color(0xFF071426),Color(0xCC142A43),Color(0xDD203B59),Color(0xFF6D8FFF),Color(0xFFBDEBFF),Color(0xFFF2F8FF))
  "blue" -> Palette(Color(0xFF071624),Color(0xFF102536),Color(0xFF18364A),Color(0xFF258BFF),Color(0xFF66D8FF),Color.White)
  "purple" -> Palette(Color(0xFF101028),Color(0xFF181830),Color(0xFF202438),Color(0xFF7950E8),Color(0xFFC084FC),Color(0xFFF4F4FA))
  "green" -> Palette(Color(0xFF06150F),Color(0xFF10251B),Color(0xFF183629),Color(0xFF16B86A),Color(0xFF62E6A3),Color.White)
  "red" -> Palette(Color(0xFF19090F),Color(0xFF2A111D),Color(0xFF381725),Color(0xFFEF3F70),Color(0xFFFF829F),Color.White)
  "gold" -> Palette(Color(0xFF191207),Color(0xFF2B2110),Color(0xFF3B2C15),Color(0xFFE7A82C),Color(0xFFFFD477),Color.White)
  "gray" -> Palette(Color(0xFF111318),Color(0xFF20232B),Color(0xFF2C303A),Color(0xFF8C96AA),Color(0xFFC0C8D6),Color.White)
  "anime" -> Palette(Color(0xFF10091F),Color(0xFF211332),Color(0xFF33204A),Color(0xFF9A48FF),Color(0xFFFF9BE8),Color.White)
  "sakura" -> Palette(Color(0xFF1C0C1B),Color(0xFF32172F),Color(0xFF492344),Color(0xFFEF72B8),Color(0xFFFFB8DF),Color.White)
  "ocean" -> Palette(Color(0xFF031C2A),Color(0xFF0A3041),Color(0xFF12485A),Color(0xFF00A8C8),Color(0xFF72E9FF),Color.White)
  "aurora" -> Palette(Color(0xFF071525),Color(0xFF10283A),Color(0xFF1A3B45),Color(0xFF32C6A0),Color(0xFF9CFFE0),Color.White)
  "sunset" -> Palette(Color(0xFF210D19),Color(0xFF38172A),Color(0xFF54213A),Color(0xFFFF6B6B),Color(0xFFFFC078),Color.White)
  "cyber" -> Palette(Color(0xFF070B18),Color(0xFF111A2D),Color(0xFF1A2940),Color(0xFF00D5FF),Color(0xFFB4FFFA),Color.White)
  "midnight" -> Palette(Color(0xFF090B1D),Color(0xFF171A36),Color(0xFF242952),Color(0xFF596DFF),Color(0xFFA8B7FF),Color.White)
  "lavender" -> Palette(Color(0xFF171027),Color(0xFF2A1D43),Color(0xFF3B2A59),Color(0xFFAA8BFF),Color(0xFFE2D6FF),Color.White)
  "light" -> Palette(Color(0xFFF3F0F9),Color.White,Color(0xFFE9E3F3),Color(0xFF8138E8),Color(0xFFB66CFF),Color(0xFF20182C))
  else -> Palette(Color(0xFF080615),Color(0xFF151126),Color(0xFF211638),Purple,Neon,Color.White)
 }
}
private val themes=listOf("winter" to "Зимняя","purple" to "Фиолетовая","blue" to "Синяя","green" to "Зелёная","red" to "Красная","gold" to "Золотая","gray" to "Серая")
class MainActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState)
  val migrations=getSharedPreferences("clickora_migrations",MODE_PRIVATE)
  if(!migrations.getBoolean("repeat_callback_defaults_v1",false)){
   val monitor=getSharedPreferences("clickora_monitor",MODE_PRIVATE)
   try{val scenarios=JSONArray(monitor.getString("scenarios","[]")?:"[]");for(i in 0 until scenarios.length()){val item=scenarios.getJSONObject(i);if(item.optInt("maxClicks",1)==1)item.put("maxClicks",1000);if(item.optLong("cooldownMs",5000L)>=5000L)item.put("cooldownMs",0L)};monitor.edit().putString("scenarios",scenarios.toString()).apply()}catch(_:Exception){}
   migrations.edit().putBoolean("repeat_callback_defaults_v1",true).apply()
  }
  val prefs=getSharedPreferences("clickora",MODE_PRIVATE)
  setContent {
   var theme by remember{mutableStateOf(prefs.getString("theme","winter")?:"winter")}
   var page by remember{mutableStateOf("Главная")}
   var bots by remember{mutableStateOf(loadBots(prefs.getString("bots","[]")?:"[]"))}
   var selected by remember{mutableLongStateOf(prefs.getLong("selected_bot",0L))}
   var botInput by remember{mutableStateOf("")};var botSearch by remember{mutableStateOf("")}
   var messageNeedle by remember{mutableStateOf(prefs.getString("message_filter","")?:"")}
   var targetMessageId by remember{mutableLongStateOf(0L)}
   var buttonNeedle by remember{mutableStateOf(prefs.getString("button_filter","")?:"")}
   var interval by remember{mutableIntStateOf(prefs.getInt("interval",0))}
   var enabled by remember{mutableStateOf(prefs.getBoolean("monitor_running",false))}
   var scenarioEnabled by remember{mutableStateOf(prefs.getBoolean("scenario_enabled",true))}
   var backgroundWork by remember{mutableStateOf(prefs.getBoolean("background_work",true))}
   var found by remember{mutableStateOf<List<CallbackButtonInfo>>(emptyList())}
   var logs by remember{mutableStateOf(listOf("Clickora запущена"))}
   var status by remember{mutableStateOf("")};var busy by remember{mutableStateOf(false)}
   val scope=rememberCoroutineScope();val tg by TelegramRuntime.state.collectAsState()
   val accounts by TelegramRuntime.accounts.collectAsState()
   val activeAccountId by TelegramRuntime.activeAccountId.collectAsState()
   var matchMode by remember{mutableStateOf(prefs.getString("match_mode","contains")?:"contains")}
   var caseSensitive by remember{mutableStateOf(prefs.getBoolean("case_sensitive",false))}
   var exactButton by remember{mutableStateOf(prefs.getBoolean("exact_button",true))}
   var clickOnce by remember{mutableStateOf(prefs.getBoolean("click_once",true))}
   var maxClicks by remember{mutableIntStateOf(prefs.getInt("max_clicks",1000).let{if(it==1)1000 else it})}
   var delayMs by remember{mutableIntStateOf(prefs.getInt("delay_ms",0))}
   var triggerMode by remember{mutableStateOf("matching")}
   var activeTriggerId by remember{mutableStateOf("")}
   var triggerItems by remember{mutableStateOf<List<JSONObject>>(emptyList())}
   var chatMessages by remember{mutableStateOf<List<ChatMessage>>(emptyList())}
   var chatDraft by remember{mutableStateOf("")}
   val accountBots=bots.filter{it.accountId==activeAccountId}
   val p=palette(theme);val scheme=if(theme=="light")lightColorScheme(primary=p.accent,secondary=p.glow,background=p.bg,surface=p.panel,surfaceVariant=p.panel2,onPrimary=Color.White,onBackground=p.fg,onSurface=p.fg) else darkColorScheme(primary=p.accent,secondary=p.glow,background=p.bg,surface=p.panel,surfaceVariant=p.panel2,onPrimary=Color.White,onBackground=p.fg,onSurface=p.fg)
   fun log(s:String){logs=(listOf(s)+logs).take(100)}
   LaunchedEffect(bots){prefs.edit().putString("bots",saveBots(bots)).apply()}
   LaunchedEffect(activeAccountId,bots){val saved=prefs.getLong("selected_bot_$activeAccountId",0L);if(accountBots.none{it.chatId==saved})selected=accountBots.firstOrNull()?.chatId?:0L else selected=saved}
    fun applyTrigger(item:JSONObject){
     activeTriggerId=item.optString("id",activeAccountId+":"+selected+":"+System.currentTimeMillis())
     messageNeedle=item.optString("messageText","");targetMessageId=item.optLong("targetMessageId",0L);buttonNeedle=item.optString("buttonText","")
     matchMode=item.optString("matchMode","contains");caseSensitive=item.optBoolean("caseSensitive",false);exactButton=item.optBoolean("exactButton",true)
     clickOnce=item.optBoolean("clickOnce",true);maxClicks=item.optInt("maxClicks",1000).let{if(it==1)1000 else it};delayMs=item.optInt("delayMs",0)
     interval=(item.optLong("cooldownMs",0L)/1000L).toInt().coerceIn(0,60);scenarioEnabled=item.optBoolean("enabled",false)
     triggerMode=item.optString("triggerMode","matching")
    }
    LaunchedEffect(selected,activeAccountId){
     prefs.edit().putLong("selected_bot_$activeAccountId",selected).apply()
     if(selected!=0L){
      val all=try{val arr=JSONArray(getSharedPreferences("clickora_monitor",MODE_PRIVATE).getString("scenarios","[]")?:"[]");(0 until arr.length()).map{arr.getJSONObject(it)}.filter{it.optString("accountId","primary")==activeAccountId&&it.optLong("chatId")==selected}}catch(_:Exception){emptyList()}
      triggerItems=all
      if(all.isNotEmpty())applyTrigger(all.first()) else {activeTriggerId=activeAccountId+":"+selected+":"+System.currentTimeMillis();targetMessageId=0L;messageNeedle="";buttonNeedle="";matchMode="contains";triggerMode="matching";caseSensitive=false;exactButton=true;clickOnce=true;maxClicks=1000;delayMs=0;interval=0;scenarioEnabled=false}
     } else {triggerItems=emptyList();activeTriggerId=""}
    }
   LaunchedEffect(selected){prefs.edit().putLong("selected_bot",selected).apply()}
   LaunchedEffect(messageNeedle){prefs.edit().putString("message_filter",messageNeedle).apply()}
   LaunchedEffect(buttonNeedle){prefs.edit().putString("button_filter",buttonNeedle).apply()}
   LaunchedEffect(interval){prefs.edit().putInt("interval",interval).apply()}
   LaunchedEffect(enabled){prefs.edit().putBoolean("monitor_running",enabled).apply()}
   LaunchedEffect(scenarioEnabled){prefs.edit().putBoolean("scenario_enabled",scenarioEnabled).apply()}
   LaunchedEffect(caseSensitive){prefs.edit().putBoolean("case_sensitive",caseSensitive).apply()}
   LaunchedEffect(exactButton){prefs.edit().putBoolean("exact_button",exactButton).apply()}
   LaunchedEffect(clickOnce){prefs.edit().putBoolean("click_once",clickOnce).apply()}
   LaunchedEffect(maxClicks){prefs.edit().putInt("max_clicks",maxClicks).apply()}
   LaunchedEffect(delayMs){prefs.edit().putInt("delay_ms",delayMs).apply()}
   LaunchedEffect(backgroundWork){prefs.edit().putBoolean("background_work",backgroundWork).apply()}
   LaunchedEffect(Unit){if(SecureTelegramCredentials.hasSaved(this@MainActivity))TelegramRuntime.start(this@MainActivity);if(prefs.getBoolean("monitor_running",false))ClickoraMonitorService.start(this@MainActivity)}
   LaunchedEffect(activeAccountId,selected,tg.authorized){
    if(selected!=0L&&tg.authorized){
     try {
      chatMessages=TelegramRuntime.chatHistory(selected,activeAccountId)
      TelegramRuntime.incomingMessages.collect{m->if(m.accountId==activeAccountId&&m.chatId==selected)chatMessages=(chatMessages.filterNot{it.messageId==m.messageId}+m).takeLast(120)}
     } catch(_:Exception){}
    }
   }
   MaterialTheme(colorScheme=scheme,typography=Typography()){Surface(Modifier.fillMaxSize(),color=p.bg){
    Column(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(p.bg,Color(0xFF14263D),Color(0xFF17243A),Color(0xFF102B31))))){
     Row(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(p.panel.copy(alpha=.96f),p.bg.copy(alpha=.94f),p.panel2.copy(alpha=.96f)))).padding(horizontal=18.dp,vertical=14.dp),verticalAlignment=Alignment.CenterVertically){
      Box(Modifier.size(42.dp).background(Brush.linearGradient(listOf(p.accent,p.glow)),RoundedCornerShape(14.dp)),contentAlignment=Alignment.Center){Icon(Icons.Rounded.NearMe,null,tint=Color.White,modifier=Modifier.size(26.dp))}
      Spacer(Modifier.width(10.dp));Column(Modifier.weight(1f)){Text("Clickora",fontSize=21.sp,fontWeight=FontWeight.Bold,color=p.fg,letterSpacing=(-.35).sp);Row(verticalAlignment=Alignment.CenterVertically){Text("TELEGRAM AUTOMATION",fontSize=9.sp,letterSpacing=1.1.sp,color=p.glow.copy(alpha=.9f));Spacer(Modifier.width(5.dp));Icon(Icons.Rounded.AcUnit,null,tint=Color(0xFFBDEBFF),modifier=Modifier.size(12.dp))}}
      Box(Modifier.size(8.dp).background(if(tg.authorized)Color(0xFF42E69A) else Color(0xFF6D6879),CircleShape));Spacer(Modifier.width(6.dp));Text(if(tg.authorized)"Онлайн" else "Оффлайн",fontSize=11.sp,color=Muted)
      IconButton(onClick={page="Аккаунты"}){Icon(Icons.Rounded.AccountCircle,null,tint=p.glow)}
      IconButton(onClick={page="Настройки"}){Icon(Icons.Rounded.Settings,null,tint=p.glow)}
     }
     Box(Modifier.weight(1f)){
      when(page){
       "Главная"->HomePage(p,tg.status,tg.authorized,accountBots.firstOrNull{it.chatId==selected},accountBots.size,found.size,enabled,{if(!enabled){if(!scenarioEnabled&&triggerItems.none{it.optBoolean("enabled",false)}){status="Сначала активируй и сохрани хотя бы один триггер"}else if(!backgroundWork){status="Включи «Работа в фоне» в настройке сценария"}else if(selected==0L||(triggerMode!="new_only"&&messageNeedle.isBlank())||buttonNeedle.isBlank()){status="Выбери бота и задай текст сообщения и callback-кнопки"}else{val scenarioId=activeTriggerId.ifBlank{activeAccountId+":"+selected+":"+System.currentTimeMillis()};activeTriggerId=scenarioId;val scenario=JSONObject().put("id",scenarioId).put("enabled",scenarioEnabled).put("accountId",activeAccountId).put("chatId",selected).put("targetMessageId",targetMessageId).put("messageText",messageNeedle).put("buttonText",buttonNeedle).put("triggerMode",triggerMode).put("matchMode",matchMode).put("caseSensitive",caseSensitive).put("exactButton",exactButton).put("clickOnce",clickOnce).put("maxClicks",maxClicks).put("delayMs",delayMs).put("cooldownMs",interval*1000L);val monitorPrefs=getSharedPreferences("clickora_monitor",MODE_PRIVATE);val oldScenarios=try{JSONArray(monitorPrefs.getString("scenarios","[]")?:"[]")}catch(_:Exception){JSONArray()};val merged=JSONArray();for(i in 0 until oldScenarios.length()){val oldScenario=oldScenarios.getJSONObject(i);if(oldScenario.optString("id")!=scenarioId)merged.put(oldScenario)};merged.put(scenario);monitorPrefs.edit().putString("scenarios",merged.toString()).apply();try{ClickoraMonitorService.start(this@MainActivity);enabled=true;log("Фоновый мониторинг запущен")}catch(e:Exception){status=e.message?:"Не удалось запустить сервис"}}}else{ClickoraMonitorService.stop(this@MainActivity);enabled=false;log("Мониторинг остановлен")}},{page="Боты"},{page="Чат"},{page="Сценарии"},{page="Журнал"})
       "Боты"->BotsPage(p,accountBots,selected,botInput,{botInput=it},botSearch,{botSearch=it},{selected=it;page="Сценарии"},{
        if(!tg.authorized)status="Сначала подключи Telegram в настройках" else {busy=true;status="Ищем бота…";scope.launch{try{val b=TelegramRuntime.addBot(botInput);val owned=b.copy(accountId=activeAccountId);if(bots.none{it.chatId==owned.chatId&&it.accountId==activeAccountId})bots=bots+owned;selected=owned.chatId;botInput="";status="Бот @${b.username} добавлен";log(status)}catch(e:Exception){status=e.message?:"Не удалось добавить бота";log(status)};busy=false}}
       },{id->bots=bots.filterNot{it.chatId==id&&it.accountId==activeAccountId};log("Бот удалён")},busy)
       "Сценарии"->ScenarioPage(p,accountBots,selected,messageNeedle,buttonNeedle,interval,scenarioEnabled,backgroundWork,found,status,busy,matchMode,caseSensitive,exactButton,clickOnce,maxClicks,delayMs,{matchMode=it},{caseSensitive=it},{exactButton=it},{clickOnce=it},{maxClicks=it},{delayMs=it},{selected=it},{messageNeedle=it},{buttonNeedle=it},{interval=it},{scenarioEnabled=it;log(if(it)"Сценарий включён" else "Сценарий выключен")},{backgroundWork=it},{triggerMode},{triggerMode=it},triggerItems.map{it.optString("id") to it.optString("buttonText","Без названия")},activeTriggerId,{id->triggerItems.firstOrNull{it.optString("id")==id}?.let{applyTrigger(it)}},{activeTriggerId=activeAccountId+":"+selected+":"+System.currentTimeMillis();messageNeedle="";targetMessageId=0L;buttonNeedle="";scenarioEnabled=false;triggerMode="matching";status="Новый триггер. Задай условия и сохрани."},{
        if(selected==0L)status="Сначала выбери бота" else {val sid=activeTriggerId.ifBlank{activeAccountId+":"+selected+":"+System.currentTimeMillis()};activeTriggerId=sid;val savedScenario=JSONObject().put("id",sid).put("enabled",scenarioEnabled).put("accountId",activeAccountId).put("chatId",selected).put("targetMessageId",targetMessageId).put("messageText",messageNeedle).put("buttonText",buttonNeedle).put("triggerMode",triggerMode).put("matchMode",matchMode).put("caseSensitive",caseSensitive).put("exactButton",exactButton).put("clickOnce",clickOnce).put("maxClicks",maxClicks).put("delayMs",delayMs).put("cooldownMs",interval*1000L);val mp=getSharedPreferences("clickora_monitor",MODE_PRIVATE);val old=try{JSONArray(mp.getString("scenarios","[]")?:"[]")}catch(_:Exception){JSONArray()};val merged=JSONArray();for(i in 0 until old.length()){val item=old.getJSONObject(i);if(item.optString("id")!=sid)merged.put(item)};merged.put(savedScenario);mp.edit().putString("scenarios",merged.toString()).apply();triggerItems=triggerItems.filterNot{it.optString("id")==sid}+savedScenario;status="Триггер сохранён";log(status)}
       },{
        val bot=accountBots.firstOrNull{it.chatId==selected}
        if(bot==null)status="Сначала добавь и выбери бота" else {busy=true;status="Ищем сообщения и кнопки…";found=emptyList();scope.launch{try{found=TelegramRuntime.findCallbackButtons(bot,messageNeedle,buttonNeedle);status=if(found.isEmpty())"Подходящих callback-кнопок не найдено" else "Найдено кнопок: ${found.size}";log(status)}catch(e:Exception){status=e.message?:"Ошибка поиска";log(status)};busy=false}}
       },{button->busy=true;status="Отправляем callback…";scope.launch{try{status=TelegramRuntime.clickCallback(button);log("Callback: ${button.buttonText} — ${status}")}catch(e:Exception){status=e.message?:"Не удалось нажать кнопку";log(status)};busy=false}},targetMessageId)
       "Чат"->ChatPage(p,accountBots,selected,accountBots.firstOrNull{it.chatId==selected},chatMessages,chatDraft,{selected=it;chatMessages=emptyList()},{chatDraft=it},{
        val bot=accountBots.firstOrNull{it.chatId==selected}
        if(bot==null)status="Сначала выбери бота" else if(!tg.authorized)status="Подключи Telegram" else {
         val outgoing=chatDraft.trim();if(outgoing.isNotEmpty()){chatDraft="";scope.launch{try{TelegramRuntime.sendText(bot.chatId,outgoing,activeAccountId);chatMessages=TelegramRuntime.chatHistory(bot.chatId,activeAccountId)}catch(e:Exception){status=e.message?:"Не удалось отправить сообщение"}}}
        }
       },{message,buttonText->scope.launch{try{status=TelegramRuntime.clickCallbackForMessage(activeAccountId,message.chatId,message.messageId,buttonText);log("Callback «$buttonText»: $status")}catch(e:Exception){status=e.message?:"Не удалось нажать кнопку"}}},{message,buttonText->messageNeedle=message.text;buttonNeedle=buttonText;selected=message.chatId;targetMessageId=message.messageId;scenarioEnabled=true;val scenarioId=activeAccountId+":"+message.chatId+":"+System.currentTimeMillis();activeTriggerId=scenarioId;val scenario=JSONObject().put("id",scenarioId).put("enabled",false).put("accountId",activeAccountId).put("chatId",message.chatId).put("targetMessageId",message.messageId).put("messageText",message.text).put("buttonText",buttonText).put("triggerMode","matching").put("matchMode",matchMode).put("caseSensitive",caseSensitive).put("exactButton",exactButton).put("clickOnce",clickOnce).put("maxClicks",maxClicks).put("delayMs",delayMs).put("cooldownMs",interval*1000L);val mp=getSharedPreferences("clickora_monitor",MODE_PRIVATE);val old=try{JSONArray(mp.getString("scenarios","[]")?:"[]")}catch(_:Exception){JSONArray()};val merged=JSONArray();for(i in 0 until old.length()){val item=old.getJSONObject(i);if(item.optString("id")!=scenarioId)merged.put(item)};merged.put(scenario);mp.edit().putString("scenarios",merged.toString()).apply();triggerItems=triggerItems+scenario;page="Сценарии";status="Шаблон сохранён. Проверь совпадение текста и включи сценарий.";log("Сохранён шаблон «$buttonText»")})
       "Журнал"->LogPage(p,logs)
       "Калькулятор"->CalculatorPage(p)
       "Аккаунты"->AccountsPage(p,accounts,activeAccountId,tg,{TelegramRuntime.addAccount(this@MainActivity)},{id->TelegramRuntime.switchAccount(this@MainActivity,id)},{id->TelegramRuntime.removeAccount(this@MainActivity,id)})
       "Темы"->ThemePage(p,theme,{theme=it;prefs.edit().putString("theme",it).apply();page="Настройки"})
       else->SettingsPage(p,theme,{page="Темы"},SecureTelegramCredentials.load(this@MainActivity)?.first?:"",SecureTelegramCredentials.hasSaved(this@MainActivity),tg,{page="Аккаунты"},{page="Журнал"},
        {id,hash->try{if(hash.isNotBlank())SecureTelegramCredentials.save(this@MainActivity,id,hash);TelegramRuntime.start(this@MainActivity)}catch(e:Exception){status=e.message?:"Ошибка сохранения API"}},
        {SecureTelegramCredentials.clear(this@MainActivity);status="API-данные удалены. TDLib-сессия хранится отдельно."})
      }
     }
     NavigationBar(containerColor=Color(0xF2181A30),contentColor=p.fg,modifier=Modifier.height(68.dp)){
      listOf(Triple("Главная",Icons.Rounded.Home,"Главная"),Triple("Журнал",Icons.Rounded.ReceiptLong,"Журнал"),Triple("Настройки",Icons.Rounded.Settings,"Настройки")).forEach{(label,icon,target)->
       NavigationBarItem(selected=page==target,onClick={page=target},icon={Icon(icon,null)},label={Text(label,fontSize=8.sp,maxLines=1)},colors=NavigationBarItemDefaults.colors(selectedIconColor=p.glow,selectedTextColor=p.glow,indicatorColor=p.accent.copy(alpha=.24f),unselectedIconColor=Muted,unselectedTextColor=Muted))
      }
     }
     if(status.isNotBlank())Text(status,color=if(status.contains("ошиб",true)||status.contains("не удалось",true))Color(0xFFFF7788) else p.glow,fontSize=10.sp,modifier=Modifier.fillMaxWidth().background(p.panel).padding(horizontal=14.dp,vertical=5.dp),maxLines=2)
    }
   }}
  }
 }
}
@Composable private fun HomePage(p:Palette,status:String,connected:Boolean,bot:BotEntry?,botCount:Int,buttonCount:Int,enabled:Boolean,onToggle:()->Unit,onBots:()->Unit,onChat:()->Unit,onScenario:()->Unit,onLog:()->Unit){
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=16.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
  Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(p.panel2,p.panel,p.bg)),RoundedCornerShape(20.dp)).border(1.dp,p.glow.copy(alpha=.25f),RoundedCornerShape(20.dp)).padding(18.dp),horizontalAlignment=Alignment.CenterHorizontally){
   Box(Modifier.size(82.dp).background(Brush.linearGradient(listOf(p.glow.copy(alpha=.5f),p.accent.copy(alpha=.22f))),CircleShape).border(1.dp,p.glow.copy(alpha=.45f),CircleShape),contentAlignment=Alignment.Center){if(p==palette("anime")||p==palette("sakura"))Image(painterResource(R.drawable.ic_mascot),contentDescription="Маскот Clickora",modifier=Modifier.size(78.dp))else Icon(if(enabled)Icons.Rounded.Pause else Icons.Rounded.PlayArrow,null,tint=p.glow,modifier=Modifier.size(42.dp))}
   Spacer(Modifier.height(8.dp));Text(if(enabled)"Автоматизация активирована" else "Автоматизация остановлена",fontSize=18.sp,fontWeight=FontWeight.Bold,color=p.fg,textAlign=TextAlign.Center)
   Text(if(enabled)"Сценарий включён" else "Нажмите для запуска",fontSize=11.sp,color=Muted)
   Spacer(Modifier.height(12.dp));Button(onClick=onToggle,colors=ButtonDefaults.buttonColors(containerColor=p.accent),shape=RoundedCornerShape(26.dp),modifier=Modifier.fillMaxWidth().heightIn(min=52.dp)){Icon(if(enabled)Icons.Rounded.Stop else Icons.Rounded.PlayArrow,null);Spacer(Modifier.width(8.dp));Text(if(enabled)"Остановить" else "Запустить автоматизацию")}
   Text(status,color=p.glow,fontSize=10.sp,maxLines=2)
  }
  Text("Выбранный бот",color=p.fg,fontWeight=FontWeight.Bold,fontSize=15.sp)
  Surface(onClick=onBots,color=p.panel,shape=RoundedCornerShape(16.dp),modifier=Modifier.fillMaxWidth().border(1.dp,Color.White.copy(alpha=.07f),RoundedCornerShape(16.dp))){Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically){if(bot?.avatarPath!=null)AsyncImage(model=File(bot.avatarPath),contentDescription=bot.title,modifier=Modifier.size(48.dp).background(p.accent.copy(alpha=.18f),CircleShape))else Box(Modifier.size(48.dp).background(p.accent.copy(alpha=.18f),CircleShape),contentAlignment=Alignment.Center){Icon(Icons.Rounded.SmartToy,null,tint=p.glow,modifier=Modifier.size(27.dp))};Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Text(bot?.title?:"Бот не выбран",color=p.fg,fontWeight=FontWeight.SemiBold);Text(bot?.let{"@${it.username}"}?:"Добавьте Telegram-бота",color=Muted,fontSize=11.sp)};Icon(Icons.Rounded.ChevronRight,null,tint=Muted)}}
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Metric(p,"Ботов",botCount.toString(),Icons.Rounded.SmartToy,Modifier.weight(1f));Metric(p,"Найдено",buttonCount.toString(),Icons.Rounded.TouchApp,Modifier.weight(1f));Metric(p,"Telegram",if(connected)"OK" else "—",Icons.Rounded.CheckCircle,Modifier.weight(1f))}
  Row(horizontalArrangement=Arrangement.spacedBy(9.dp)){
   OutlinedButton(onClick=onChat,modifier=Modifier.weight(1f),shape=RoundedCornerShape(14.dp),colors=ButtonDefaults.outlinedButtonColors(contentColor=p.glow)){Icon(Icons.Rounded.Chat,null);Spacer(Modifier.width(6.dp));Text("Открыть чат")}
   Button(onClick=onScenario,modifier=Modifier.weight(1f),shape=RoundedCornerShape(14.dp),colors=ButtonDefaults.buttonColors(containerColor=p.accent)){Icon(Icons.Rounded.Tune,null);Spacer(Modifier.width(6.dp));Text("Сценарий")}
  }
  HomeAction(p,"Журнал действий","История автоматических нажатий и ошибок",Icons.Rounded.History,onLog)
 }
}
@Composable private fun Metric(p:Palette,label:String,value:String,icon:androidx.compose.ui.graphics.vector.ImageVector,modifier:Modifier){Column(modifier.background(p.panel,RoundedCornerShape(15.dp)).padding(12.dp)){Icon(icon,null,tint=p.glow,modifier=Modifier.size(18.dp));Spacer(Modifier.height(7.dp));Text(value,color=p.fg,fontSize=19.sp,fontWeight=FontWeight.Bold);Text(label,color=Muted,fontSize=9.sp)}}
@Composable private fun HomeAction(p:Palette,title:String,subtitle:String,icon:androidx.compose.ui.graphics.vector.ImageVector,onClick:()->Unit){Surface(onClick=onClick,color=p.panel,shape=RoundedCornerShape(15.dp),modifier=Modifier.fillMaxWidth()){Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically){Icon(icon,null,tint=p.glow);Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Text(title,color=p.fg,fontWeight=FontWeight.SemiBold);Text(subtitle,color=Muted,fontSize=10.sp)};Icon(Icons.Rounded.ChevronRight,null,tint=Muted)}}}
@Composable private fun BotsPage(p:Palette,bots:List<BotEntry>,selected:Long,input:String,onInput:(String)->Unit,search:String,onSearch:(String)->Unit,onSelect:(Long)->Unit,onAdd:()->Unit,onRemove:(Long)->Unit,busy:Boolean){
 val filtered=bots.filter{it.title.contains(search,true)||it.username.contains(search,true)}
 Column(Modifier.fillMaxSize().padding(horizontal=16.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){Text("Выбор бота",fontSize=22.sp,fontWeight=FontWeight.Bold,color=p.fg,modifier=Modifier.weight(1f));Icon(Icons.Rounded.Search,null,tint=p.glow)}
  OutlinedTextField(search,onSearch,modifier=Modifier.fillMaxWidth(),placeholder={Text("Поиск по названию…")},leadingIcon={Icon(Icons.Rounded.Search,null)},singleLine=true,shape=RoundedCornerShape(16.dp))
  OutlinedTextField(input,onInput,modifier=Modifier.fillMaxWidth(),label={Text("@username нового бота")},singleLine=true,shape=RoundedCornerShape(16.dp))
  Button(onClick=onAdd,enabled=input.isNotBlank()&&!busy,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=p.accent),shape=RoundedCornerShape(14.dp)){if(busy)CircularProgressIndicator(Modifier.size(17.dp),color=Color.White,strokeWidth=2.dp) else Icon(Icons.Rounded.Add,null);Spacer(Modifier.width(7.dp));Text("Добавить бота")}
  Text("Мои боты · ${filtered.size}",color=p.fg,fontWeight=FontWeight.Bold)
  LazyColumn(verticalArrangement=Arrangement.spacedBy(7.dp),modifier=Modifier.weight(1f)){items(filtered,key={it.chatId}){bot->
   Surface(color=if(selected==bot.chatId)p.accent.copy(alpha=.22f) else p.panel,shape=RoundedCornerShape(16.dp),modifier=Modifier.fillMaxWidth().border(1.dp,if(selected==bot.chatId)p.glow.copy(alpha=.55f) else Color.White.copy(alpha=.07f),RoundedCornerShape(16.dp)).clickable{onSelect(bot.chatId)}.then(if(selected==bot.chatId)Modifier.border(1.dp,p.glow.copy(alpha=.65f),RoundedCornerShape(16.dp)) else Modifier)){
    Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){if(bot.avatarPath!=null)AsyncImage(model=bot.avatarPath?.let{File(it)},contentDescription=bot.title,modifier=Modifier.size(42.dp).background(p.panel2,CircleShape))else Box(Modifier.size(42.dp).background(p.accent.copy(alpha=.2f),CircleShape),contentAlignment=Alignment.Center){Icon(Icons.Rounded.SmartToy,null,tint=p.glow)};Spacer(Modifier.width(10.dp));Column(Modifier.weight(1f)){Text(bot.title,color=p.fg,fontWeight=FontWeight.SemiBold);Text("@${bot.username}",color=Muted,fontSize=11.sp)};if(selected==bot.chatId)Icon(Icons.Rounded.CheckCircle,null,tint=p.glow) else Icon(Icons.Rounded.ChevronRight,null,tint=Muted);IconButton(onClick={onRemove(bot.chatId)}){Icon(Icons.Rounded.DeleteOutline,null,tint=Muted)}}
   }
  }}
 }
}
@Composable private fun GlassPanel(p:Palette,content:@Composable ColumnScope.()->Unit){
 Surface(color=Color.White.copy(alpha=.055f),shape=RoundedCornerShape(18.dp),modifier=Modifier.fillMaxWidth().border(1.dp,Brush.linearGradient(listOf(Color.White.copy(alpha=.28f),p.glow.copy(alpha=.18f),Color.White.copy(alpha=.07f))),RoundedCornerShape(18.dp)),shadowElevation=8.dp){
  Column(Modifier.background(Brush.linearGradient(listOf(Color.White.copy(alpha=.055f),p.accent.copy(alpha=.045f),Color.Transparent))).padding(13.dp),content=content)
 }
}
@Composable private fun ScenarioPage(p:Palette,bots:List<BotEntry>,selected:Long,message:String,button:String,interval:Int,enabled:Boolean,background:Boolean,found:List<CallbackButtonInfo>,status:String,busy:Boolean,matchMode:String,caseSensitive:Boolean,exactButton:Boolean,clickOnce:Boolean,maxClicks:Int,delayMs:Int,onMatchMode:(String)->Unit,onCaseSensitive:(Boolean)->Unit,onExactButton:(Boolean)->Unit,onClickOnce:(Boolean)->Unit,onMaxClicks:(Int)->Unit,onDelayMs:(Int)->Unit,onBot:(Long)->Unit,onMessage:(String)->Unit,onButton:(String)->Unit,onInterval:(Int)->Unit,onEnabled:(Boolean)->Unit,onBackground:(Boolean)->Unit,triggerMode:String,onTriggerMode:(String)->Unit,triggers:List<Pair<String,String>>,activeTriggerId:String,onSelectTrigger:(String)->Unit,onAddTrigger:()->Unit,onSave:()->Unit,onScan:()->Unit,onClick:(CallbackButtonInfo)->Unit,targetMessageId:Long){
  val context=LocalContext.current
  var zoneId by remember{mutableStateOf(ZoneId.systemDefault().id)}
  var zoneMenu by remember{mutableStateOf(false)}
  var scheduleStatus by remember{mutableStateOf("")}
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=16.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(11.dp)){
  Text("Настройка сценария",fontSize=22.sp,fontWeight=FontWeight.Bold,color=p.fg)
  GlassPanel(p){
   Column(verticalArrangement=Arrangement.spacedBy(9.dp)){
    Row(verticalAlignment=Alignment.CenterVertically){Text("Триггеры этого бота",color=p.fg,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f));Text("${triggers.size}",color=p.glow)}
    triggers.forEachIndexed{index,item->Surface(onClick={onSelectTrigger(item.first)},color=if(item.first==activeTriggerId)p.accent.copy(alpha=.22f) else Color.White.copy(alpha=.045f),shape=RoundedCornerShape(12.dp),modifier=Modifier.fillMaxWidth().border(1.dp,if(item.first==activeTriggerId)p.glow.copy(alpha=.7f) else Color.White.copy(alpha=.12f),RoundedCornerShape(12.dp))){Row(Modifier.padding(11.dp),verticalAlignment=Alignment.CenterVertically){Text("${index+1}.",color=p.glow);Spacer(Modifier.width(8.dp));Text(item.second.ifBlank{"Без названия"},color=p.fg,modifier=Modifier.weight(1f));if(item.first==activeTriggerId)Icon(Icons.Rounded.CheckCircle,null,tint=p.glow)}}}
    OutlinedButton(onClick=onAddTrigger,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(13.dp)){Icon(Icons.Rounded.Add,null);Spacer(Modifier.width(6.dp));Text("Добавить триггер")}
   }
  }
  Text("Режим работы",color=p.fg,fontWeight=FontWeight.SemiBold)
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.fillMaxWidth()){
   FilterChip(selected=triggerMode=="new_only",onClick={onTriggerMode("new_only")},label={Text("Только новые")},leadingIcon={Icon(Icons.Rounded.FlashOn,null)},colors=FilterChipDefaults.filterChipColors(selectedContainerColor=p.accent.copy(alpha=.28f),selectedLabelColor=p.glow))
   FilterChip(selected=triggerMode=="matching",onClick={onTriggerMode("matching")},label={Text("По совпадению")},leadingIcon={Icon(Icons.Rounded.FilterAlt,null)},colors=FilterChipDefaults.filterChipColors(selectedContainerColor=p.accent.copy(alpha=.28f),selectedLabelColor=p.glow))
  }
  Text(if(triggerMode=="new_only")"Нажимает кнопку только в новых входящих сообщениях." else "Ищет совпадение текста сообщения и названия callback-кнопки.",color=Muted,fontSize=11.sp)
  Text("Бот",color=p.fg,fontWeight=FontWeight.SemiBold)
  var botMenu by remember{mutableStateOf(false)}
  Box{
   Surface(onClick={botMenu=true},color=p.panel,shape=RoundedCornerShape(14.dp),modifier=Modifier.fillMaxWidth().border(1.dp,p.glow.copy(alpha=.25f),RoundedCornerShape(14.dp))){Row(Modifier.padding(13.dp),verticalAlignment=Alignment.CenterVertically){Icon(Icons.Rounded.SmartToy,null,tint=p.glow);Spacer(Modifier.width(10.dp));Column(Modifier.weight(1f)){Text(bots.firstOrNull{it.chatId==selected}?.title?:"Выбрать бота",color=p.fg,fontWeight=FontWeight.SemiBold);Text(bots.firstOrNull{it.chatId==selected}?.let{"@"+it.username}?: "Список ботов",color=Muted,fontSize=11.sp)};Icon(Icons.Rounded.ExpandMore,null,tint=Muted)}}
   DropdownMenu(expanded=botMenu,onDismissRequest={botMenu=false}){bots.forEach{bot->DropdownMenuItem(text={Text(bot.title+"  @"+bot.username)},onClick={onBot(bot.chatId);botMenu=false},leadingIcon={Icon(Icons.Rounded.SmartToy,null)})}}
  }
  OutlinedTextField(message,onMessage,modifier=Modifier.fillMaxWidth(),label={Text("Сообщение")},placeholder={Text("Нажмите эту кнопку!")},shape=RoundedCornerShape(15.dp))
  if(targetMessageId>0L)Text("Закреплено сообщение ID $targetMessageId. Автоматизация будет проверять только его.",color=p.glow,fontSize=11.sp)
  OutlinedTextField(button,onButton,modifier=Modifier.fillMaxWidth(),label={Text("Callback-кнопка")},placeholder={Text("Получить награду")},shape=RoundedCornerShape(15.dp))
  Text("Пауза между нажатиями: ${interval} сек.",color=p.fg,fontWeight=FontWeight.Medium)
  Slider(value=interval.toFloat(),onValueChange={onInterval(it.toInt().coerceIn(0,60))},valueRange=0f..60f,steps=59,colors=SliderDefaults.colors(thumbColor=p.glow,activeTrackColor=p.accent))
  Text("Режим совпадения сообщения",color=p.fg,fontWeight=FontWeight.SemiBold)
  Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("contains" to "Содержит","exact" to "Точно","regex" to "Regex").forEach{(key,label)->FilterChip(selected=matchMode==key,onClick={onMatchMode(key)},label={Text(label)},colors=FilterChipDefaults.filterChipColors(selectedContainerColor=p.accent.copy(alpha=.25f),selectedLabelColor=p.glow))}}
  ToggleRow(p,"Учитывать регистр",caseSensitive,onCaseSensitive);ToggleRow(p,"Точное совпадение кнопки",exactButton,onExactButton);ToggleRow(p,"Не нажимать повторно на сообщение",clickOnce,onClickOnce)
  Text(if(maxClicks==0)"Максимум нажатий: без ограничений" else "Максимум нажатий: $maxClicks",color=p.fg);Slider(value=maxClicks.toFloat(),onValueChange={onMaxClicks(it.toInt().coerceIn(0,1000))},valueRange=0f..1000f,steps=99)
  Text("Задержка перед нажатием: $delayMs мс",color=p.fg);Slider(value=delayMs.toFloat(),onValueChange={onDelayMs(it.toInt().coerceIn(0,10000))},valueRange=0f..10000f,steps=19)
  ToggleRow(p,"Активировать сценарий",enabled,onEnabled);ToggleRow(p,"Работа в фоне",background,onBackground)
  OutlinedButton(onClick=onSave,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(12.dp)){Icon(Icons.Rounded.Save,null);Spacer(Modifier.width(7.dp));Text("Сохранить этот триггер")}
  Button(onClick=onScan,enabled=bots.isNotEmpty()&&!busy,modifier=Modifier.fillMaxWidth().heightIn(min=50.dp),colors=ButtonDefaults.buttonColors(containerColor=p.accent),shape=RoundedCornerShape(26.dp)){Icon(Icons.Rounded.Search,null);Spacer(Modifier.width(7.dp));Text("Найти сообщения и кнопки")}
  if(status.isNotBlank())Text(status,color=p.glow,fontSize=11.sp)
  Divider(color=p.panel2)
  Text("Отложенное нажатие первой кнопки",color=p.fg,fontWeight=FontWeight.Bold)
  Text("Кнопка уже должна находиться в сообщении бота. Clickora нажмёт её в выбранный момент, без ожидания нового сообщения.",color=Muted,fontSize=11.sp)
  Box {
   OutlinedButton(onClick={zoneMenu=true},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(12.dp)) {
    Icon(Icons.Rounded.Public,null);Spacer(Modifier.width(7.dp));Text("Часовой пояс: $zoneId");Icon(Icons.Rounded.ExpandMore,null)
   }
   DropdownMenu(expanded=zoneMenu,onDismissRequest={zoneMenu=false}) {
    listOf(ZoneId.systemDefault().id,"UTC","Europe/Berlin","Europe/Moscow","Asia/Dubai","Asia/Tokyo","America/New_York","America/Los_Angeles").distinct().forEach { zone ->
     DropdownMenuItem(text={Text(zone)},onClick={zoneId=zone;zoneMenu=false})
    }
   }
  }
  Text("Время переводится в UTC timestamp с учётом летнего времени выбранного региона.",color=Muted,fontSize=10.sp)
  Text("Найденные callback-кнопки · ${found.size}",color=p.fg,fontWeight=FontWeight.Bold)
  found.forEach{b->Surface(color=p.panel,shape=RoundedCornerShape(15.dp),modifier=Modifier.fillMaxWidth()){
   Column(Modifier.padding(13.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
    Text(b.buttonText,color=p.fg,fontWeight=FontWeight.Bold)
    Text(b.messageText.ifBlank{"Сообщение без текста"},color=Muted,fontSize=11.sp,maxLines=2)
    Button(onClick={onClick(b)},enabled=!busy,colors=ButtonDefaults.buttonColors(containerColor=p.accent),modifier=Modifier.fillMaxWidth()){
     Icon(Icons.Rounded.TouchApp,null);Spacer(Modifier.width(7.dp));Text("Нажать сейчас")
    }
    OutlinedButton(onClick={
     val alarm=context.getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager
     if(android.os.Build.VERSION.SDK_INT>=31&&!alarm.canScheduleExactAlarms()){
      scheduleStatus="Разреши точные будильники для Clickora, затем снова нажми «Запланировать»"
      try{context.startActivity(android.content.Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+context.packageName)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))}catch(_:Exception){}
     } else {
      val zone=ZoneId.of(zoneId)
      val now=ZonedDateTime.now(zone)
      DatePickerDialog(context,{_,year,month,day->
       TimePickerDialog(context,{_,hour,minute->
        try{
         val at=LocalDate.of(year,month+1,day).atTime(hour,minute).atZone(zone).toInstant().toEpochMilli()
         val id=TelegramActionScheduler.scheduleCallback(context,b.accountId,b.chatId,b.messageId,b.buttonText,at)
         scheduleStatus="Запланировано: "+java.time.Instant.ofEpochMilli(at).atZone(zone)+" ($zoneId), ID "+id
        }catch(e:Exception){scheduleStatus=e.message?:"Не удалось запланировать"}
       },now.hour,now.minute,false).show()
      },now.year,now.monthValue-1,now.dayOfMonth).apply{datePicker.minDate=System.currentTimeMillis()}.show()
     }
    },modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(12.dp)){
     Icon(Icons.Rounded.Schedule,null);Spacer(Modifier.width(7.dp));Text("Запланировать по времени")
    }
   }
  }}
  if(scheduleStatus.isNotBlank())Text(scheduleStatus,color=p.glow,fontSize=11.sp)
  Text("Мониторинг реагирует на новые события TDLib. Запуск и остановка службы — на главном экране.",color=Muted,fontSize=10.sp)
 }
}
@Composable private fun ToggleRow(p:Palette,label:String,value:Boolean,onChange:(Boolean)->Unit){Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(label,color=p.fg,fontSize=13.sp,modifier=Modifier.weight(1f));Switch(checked=value,onCheckedChange=onChange,colors=SwitchDefaults.colors(checkedThumbColor=Color.White,checkedTrackColor=p.accent))}}
@Composable private fun LogPage(p:Palette,logs:List<String>){
 val context=LocalContext.current
 val important=remember{try{val a=JSONArray(context.getSharedPreferences("clickora_monitor_stats",android.content.Context.MODE_PRIVATE).getString("important_events","[]")?:"[]");(0 until a.length()).map{a.getJSONObject(it).optString("text")}.reversed()}catch(_:Exception){emptyList()}}
 val entries=(important+logs).distinct()
 Column(Modifier.fillMaxSize().padding(16.dp)){
  Text("Журнал действий",fontSize=22.sp,fontWeight=FontWeight.Bold,color=p.fg)
  Text("Результаты нажатий и ошибки",fontSize=11.sp,color=Muted)
  Spacer(Modifier.height(12.dp))
  LazyColumn(verticalArrangement=Arrangement.spacedBy(7.dp)){items(entries){entry->Surface(color=Color.White.copy(alpha=.055f),shape=RoundedCornerShape(14.dp),modifier=Modifier.fillMaxWidth().border(1.dp,Color.White.copy(alpha=.12f),RoundedCornerShape(14.dp))){Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){Icon(if(entry.startsWith("✓"))Icons.Rounded.CheckCircle else if(entry.startsWith("✕"))Icons.Rounded.ErrorOutline else Icons.Rounded.History,null,tint=if(entry.startsWith("✓"))Color(0xFF58D9A0) else if(entry.startsWith("✕"))Color(0xFFFF718D) else p.glow);Spacer(Modifier.width(10.dp));Text(entry,color=p.fg,fontSize=12.sp)}}}}
 }
}
@Composable private fun SettingsPage(p:Palette,theme:String,onThemes:()->Unit,apiId:String,credentialsSaved:Boolean,tg:TelegramUiState,onAccounts:()->Unit,onLog:()->Unit,onSaveApi:(String,String)->Unit,onDeleteApi:()->Unit){
 var id by remember(apiId){mutableStateOf(apiId)}
 var hash by remember{mutableStateOf("")}
 var notifications by remember{mutableStateOf(true)}
 val themeName=themes.firstOrNull{it.first==theme}?.second?:"Фиолетовая"
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=16.dp,vertical=10.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
  Text("Настройки",fontSize=23.sp,fontWeight=FontWeight.Bold,color=p.fg)
  Text("Общие настройки",color=p.fg,fontWeight=FontWeight.SemiBold)
  Column(Modifier.fillMaxWidth().background(p.panel,RoundedCornerShape(16.dp)).border(1.dp,Color.White.copy(alpha=.06f),RoundedCornerShape(16.dp))){
   SettingsRow(p,"Тема приложения",themeName,Icons.Rounded.Palette,onThemes)
   HorizontalDivider(color=Color.White.copy(alpha=.06f))
   SettingsRow(p,"Язык","Русский",Icons.Rounded.Language,{})
   HorizontalDivider(color=Color.White.copy(alpha=.06f))
   Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically){Icon(Icons.Rounded.Notifications,null,tint=p.glow);Spacer(Modifier.width(12.dp));Text("Уведомления",color=p.fg,modifier=Modifier.weight(1f));Switch(checked=notifications,onCheckedChange={notifications=it},colors=SwitchDefaults.colors(checkedThumbColor=Color.White,checkedTrackColor=p.accent))}
  }
  Text("Telegram API",color=p.fg,fontWeight=FontWeight.SemiBold)
  Column(Modifier.fillMaxWidth().background(p.panel,RoundedCornerShape(16.dp)).border(1.dp,Color.White.copy(alpha=.06f),RoundedCornerShape(16.dp)).padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
   OutlinedTextField(id,{id=it.filter(Char::isDigit)},modifier=Modifier.fillMaxWidth(),label={Text("API ID")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),singleLine=true,shape=RoundedCornerShape(12.dp))
   OutlinedTextField(hash,{hash=it.trim()},modifier=Modifier.fillMaxWidth(),label={Text(if(credentialsSaved)"API Hash · пусто = оставить сохранённый" else "API Hash")},visualTransformation=PasswordVisualTransformation(),singleLine=true,shape=RoundedCornerShape(12.dp))
   Button(onClick={onSaveApi(id,hash);hash=""},enabled=id.isNotBlank()&&(hash.isNotBlank()||credentialsSaved),modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=p.accent),shape=RoundedCornerShape(12.dp)){Text("Сохранить и подключить")}
   Row(verticalAlignment=Alignment.CenterVertically){Icon(if(credentialsSaved)Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,null,tint=if(credentialsSaved)Color(0xFF42D392) else Muted);Spacer(Modifier.width(7.dp));Text(if(credentialsSaved)"Подключено · ${tg.status}" else "Не подключено",color=if(credentialsSaved)Color(0xFF42D392) else Muted,fontSize=11.sp)}
   if(credentialsSaved)TextButton(onClick=onDeleteApi){Text("Удалить API-данные",color=Muted)}
  }
  Text("Дополнительно",color=p.fg,fontWeight=FontWeight.SemiBold)
  Column(Modifier.fillMaxWidth().background(p.panel,RoundedCornerShape(16.dp)).border(1.dp,Color.White.copy(alpha=.06f),RoundedCornerShape(16.dp))){
   SettingsRow(p,"Аккаунты Telegram","Профиль и переключение аккаунтов",Icons.Rounded.ManageAccounts,onAccounts)
   HorizontalDivider(color=Color.White.copy(alpha=.06f))
   SettingsRow(p,"Журнал действий","История нажатий и ошибок",Icons.Rounded.ReceiptLong,onLog)
  }
  Text("API Hash хранится в Android Keystore. Локальная TDLib-сессия находится в приватном каталоге приложения.",color=Muted,fontSize=10.sp)
 }
}
@Composable private fun SettingsRow(p:Palette,title:String,subtitle:String,icon:androidx.compose.ui.graphics.vector.ImageVector,onClick:()->Unit){
 Surface(onClick=onClick,color=Color.Transparent,modifier=Modifier.fillMaxWidth()){
  Row(Modifier.padding(horizontal=14.dp,vertical=13.dp),verticalAlignment=Alignment.CenterVertically){
   Icon(icon,null,tint=p.glow);Spacer(Modifier.width(12.dp))
   Column(Modifier.weight(1f)){Text(title,color=p.fg,fontSize=13.sp,fontWeight=FontWeight.Medium);Text(subtitle,color=Muted,fontSize=10.sp)}
   Icon(Icons.Rounded.ChevronRight,null,tint=Muted)
  }
 }
}
@Composable private fun ThemePage(p:Palette,selected:String,onApply:(String)->Unit){
 var choice by remember(selected){mutableStateOf(selected)}
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=16.dp,vertical=10.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
  Text("Выбор темы",fontSize=22.sp,fontWeight=FontWeight.Bold,color=p.fg)
  themes.chunked(2).forEach{pair->
   Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
    pair.forEach{(key,label)->
     val pal=palette(key)
     Surface(onClick={choice=key},color=p.panel,shape=RoundedCornerShape(16.dp),modifier=Modifier.weight(1f).border(if(choice==key)2.dp else 1.dp,if(choice==key)p.glow else Color.White.copy(alpha=.08f),RoundedCornerShape(16.dp))){
      Column(Modifier.padding(8.dp)){
       Box(Modifier.fillMaxWidth().height(104.dp).background(Brush.linearGradient(listOf(pal.glow,pal.accent,pal.bg)),RoundedCornerShape(12.dp)),contentAlignment=Alignment.Center){
        Column(horizontalAlignment=Alignment.CenterHorizontally){Text("✦",color=Color.White,fontSize=24.sp);Text("Clickora",color=Color.White,fontWeight=FontWeight.Bold,fontSize=14.sp)}
        if(choice==key)Box(Modifier.align(Alignment.TopEnd).padding(7.dp).size(20.dp).background(Color(0xFFB88CFF),CircleShape),contentAlignment=Alignment.Center){Icon(Icons.Rounded.Check,null,tint=Color.White,modifier=Modifier.size(13.dp))}
       }
       Spacer(Modifier.height(7.dp));Text(label,color=p.fg,fontSize=13.sp,fontWeight=FontWeight.SemiBold)
      }
     }
    }
    if(pair.size==1)Spacer(Modifier.weight(1f))
   }
  }
  Button(onClick={onApply(choice)},modifier=Modifier.fillMaxWidth().height(50.dp),colors=ButtonDefaults.buttonColors(containerColor=p.accent),shape=RoundedCornerShape(25.dp)){Text("Применить")}
 }
}
@OptIn(ExperimentalFoundationApi::class) @Composable private fun ChatPage(p:Palette,bots:List<BotEntry>,selected:Long,bot:BotEntry?,messages:List<ChatMessage>,draft:String,onSelectBot:(Long)->Unit,onDraft:(String)->Unit,onSend:()->Unit,onCallback:(ChatMessage,String)->Unit,onTemplate:(ChatMessage,String)->Unit){
 val listState=rememberLazyListState()
  var chatPickerOpen by remember{mutableStateOf(false)}
 LaunchedEffect(bot?.chatId){if(messages.isNotEmpty())listState.scrollToItem(messages.lastIndex)}
 LaunchedEffect(messages.size){if(messages.isNotEmpty())listState.animateScrollToItem(messages.lastIndex)}
 Column(Modifier.fillMaxSize().background(p.bg).padding(horizontal=14.dp,vertical=8.dp)){
   Box {
    Surface(onClick={chatPickerOpen=true},color=p.panel,shape=RoundedCornerShape(16.dp),modifier=Modifier.fillMaxWidth().border(1.dp,Color.White.copy(alpha=.07f),RoundedCornerShape(16.dp))){
     Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){
      if(bot?.avatarPath!=null)AsyncImage(model=File(bot.avatarPath),contentDescription=bot.title,modifier=Modifier.size(44.dp).background(p.panel2,CircleShape)) else Box(Modifier.size(44.dp).background(p.accent.copy(alpha=.2f),CircleShape),contentAlignment=Alignment.Center){Icon(Icons.Rounded.SmartToy,null,tint=p.glow)}
      Spacer(Modifier.width(10.dp));Column(Modifier.weight(1f)){Text(bot?.title?:"Выбрать чат",fontSize=16.sp,fontWeight=FontWeight.Bold,color=p.fg);Text(bot?.let{"@"+it.username}?: "Нажми, чтобы выбрать чат с ботом",color=Muted,fontSize=11.sp)}
      Icon(Icons.Rounded.ExpandMore,null,tint=p.glow)
     }
    }
    DropdownMenu(expanded=chatPickerOpen,onDismissRequest={chatPickerOpen=false},modifier=Modifier.background(p.panel).heightIn(max=360.dp)){
     if(bots.isEmpty())DropdownMenuItem(text={Text("Сначала добавь бота",color=Muted)},onClick={chatPickerOpen=false},enabled=false)
     bots.forEach{item->
      DropdownMenuItem(
       text={Column{Text(item.title,color=p.fg);Text("@"+item.username,color=Muted,fontSize=11.sp)}},
       leadingIcon={if(item.avatarPath!=null)AsyncImage(model=File(item.avatarPath),contentDescription=null,modifier=Modifier.size(34.dp).clip(CircleShape))else Icon(Icons.Rounded.SmartToy,null,tint=p.glow)},
       trailingIcon={if(item.chatId==selected)Icon(Icons.Rounded.CheckCircle,null,tint=p.glow)},
       onClick={onSelectBot(item.chatId);chatPickerOpen=false}
      )
     }
    }
   }
   Spacer(Modifier.height(10.dp))
  Text("Нажми кнопку для действия · зажми, чтобы добавить шаблон в автоматизацию",color=Muted,fontSize=10.sp)
  if(bot==null){Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){Text("Открой «Боты» и выбери Telegram-бота",color=Muted,textAlign=TextAlign.Center)}} else {
   if(messages.isEmpty())Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){Column(horizontalAlignment=Alignment.CenterHorizontally){Icon(Icons.Rounded.Forum,null,tint=p.glow,modifier=Modifier.size(38.dp));Spacer(Modifier.height(8.dp));Text("Сообщений пока нет",color=p.fg,fontWeight=FontWeight.SemiBold);Text("Когда бот пришлёт сообщение, оно появится здесь",color=Muted,fontSize=11.sp,textAlign=TextAlign.Center)}} else LazyColumn(state=listState,modifier=Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(vertical=8.dp)){
    items(messages,key={it.messageId}){msg->
     Row(Modifier.fillMaxWidth(),horizontalArrangement=if(msg.outgoing)Arrangement.End else Arrangement.Start){
      Column(Modifier.widthIn(max=310.dp).background(if(msg.outgoing)p.accent.copy(alpha=.22f) else p.panel,RoundedCornerShape(16.dp)).border(1.dp,if(msg.outgoing)p.glow.copy(alpha=.18f) else Color.White.copy(alpha=.05f),RoundedCornerShape(16.dp)).padding(11.dp)){
       if(msg.imagePath!=null){AsyncImage(model=File(msg.imagePath),contentDescription="Изображение из сообщения",modifier=Modifier.fillMaxWidth().heightIn(max=260.dp).clip(RoundedCornerShape(12.dp)),contentScale=ContentScale.Fit)}
       if(msg.text.isNotBlank())Text(msg.text,color=p.fg,fontSize=13.sp) else if(msg.imagePath==null)Text("Медиа или сообщение без текста",color=Muted,fontSize=12.sp)
       msg.buttons.forEach{label->Spacer(Modifier.height(5.dp));Surface(color=p.accent.copy(alpha=.18f),shape=RoundedCornerShape(10.dp),modifier=Modifier.fillMaxWidth().combinedClickable(onClick={onCallback(msg,label)},onLongClick={onTemplate(msg,label)})){Row(Modifier.padding(horizontal=10.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center){Icon(Icons.Rounded.TouchApp,null,tint=p.glow,modifier=Modifier.size(14.dp));Spacer(Modifier.width(6.dp));Text(label,color=p.glow,fontSize=12.sp,fontWeight=FontWeight.SemiBold)}}}
      }
     }
    }
   }
   Spacer(Modifier.height(8.dp))
   Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
    OutlinedTextField(draft,onDraft,modifier=Modifier.weight(1f),placeholder={Text("Сообщение…")},singleLine=true,shape=RoundedCornerShape(16.dp))
    IconButton(onClick=onSend,enabled=draft.isNotBlank(),modifier=Modifier.size(50.dp).background(p.accent,CircleShape)){Icon(Icons.Rounded.Send,null,tint=Color.White)}
   }
  }
 }
}
@Composable private fun AccountsPage(p:Palette,accounts:List<TelegramAccount>,activeId:String,tg:TelegramUiState,onAdd:()->Unit,onSwitch:(String)->Unit,onRemove:(String)->Unit){
 var phone by remember(activeId){mutableStateOf("")};var code by remember(activeId){mutableStateOf("")};var password by remember(activeId){mutableStateOf("")}
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
  Text("Аккаунты Telegram",fontSize=25.sp,fontWeight=FontWeight.ExtraBold,color=p.fg)
  Text("Каждый аккаунт хранит собственную сессию и список ботов.",fontSize=12.sp,color=Muted)
  Button(onClick=onAdd,modifier=Modifier.fillMaxWidth().heightIn(min=50.dp),shape=RoundedCornerShape(26.dp),colors=ButtonDefaults.buttonColors(containerColor=p.accent)){Icon(Icons.Rounded.PersonAdd,null);Spacer(Modifier.width(8.dp));Text("Добавить аккаунт")}
  accounts.forEach{account->
   Surface(color=if(account.accountId==activeId)p.accent.copy(alpha=.16f) else p.panel,shape=RoundedCornerShape(18.dp),modifier=Modifier.fillMaxWidth().clickable{onSwitch(account.accountId)}.then(if(account.accountId==activeId)Modifier.border(1.dp,p.glow.copy(alpha=.6f),RoundedCornerShape(18.dp)) else Modifier)){
    Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically){
     if(account.photoPath!=null)AsyncImage(model=File(account.photoPath),contentDescription="Аватар профиля",modifier=Modifier.size(50.dp).background(p.panel2,CircleShape),contentScale=ContentScale.Crop) else Box(Modifier.size(50.dp).background(p.panel2,CircleShape),contentAlignment=Alignment.Center){Icon(Icons.Rounded.Person,null,tint=p.glow)}
     Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Text(account.displayName,color=p.fg,fontWeight=FontWeight.Bold);Text(if(account.username.isNotBlank())"@"+account.username else "Без username",color=Muted,fontSize=11.sp);Text("ID: "+account.telegramId,color=Muted,fontSize=10.sp);Text(account.status,color=if(account.authorized)Color(0xFF40D9A2) else Muted,fontSize=10.sp)}
     if(account.accountId==activeId)Icon(Icons.Rounded.CheckCircle,null,tint=p.glow)
     if(accounts.size>1)IconButton(onClick={onRemove(account.accountId)}){Icon(Icons.Rounded.DeleteOutline,null,tint=Muted)}
    }
   }
  }
  Text("Авторизация выбранного аккаунта",color=p.fg,fontWeight=FontWeight.SemiBold)
  Text(tg.status,color=if(tg.authorized)Color(0xFF40D9A2) else Muted,fontSize=12.sp)
  if(tg.needsPhone){OutlinedTextField(phone,{phone=it},modifier=Modifier.fillMaxWidth(),label={Text("Номер телефона")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Phone),shape=RoundedCornerShape(14.dp));Button(onClick={TelegramRuntime.submitPhone(phone,activeId)},enabled=phone.isNotBlank(),modifier=Modifier.fillMaxWidth()){Text("Получить код")}}
  if(tg.needsCode){OutlinedTextField(code,{code=it.filter(Char::isDigit)},modifier=Modifier.fillMaxWidth(),label={Text("Код Telegram")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),shape=RoundedCornerShape(14.dp));Button(onClick={TelegramRuntime.submitCode(code,activeId)},enabled=code.isNotBlank(),modifier=Modifier.fillMaxWidth()){Text("Подтвердить код")}}
  if(tg.needsPassword){OutlinedTextField(password,{password=it},modifier=Modifier.fillMaxWidth(),label={Text("Пароль 2FA")},visualTransformation=PasswordVisualTransformation(),shape=RoundedCornerShape(14.dp));Button(onClick={TelegramRuntime.submitPassword(password,activeId);password=""},enabled=password.isNotBlank(),modifier=Modifier.fillMaxWidth()){Text("Войти")}}
 }
}


private class CalcParser(private val s:String){
 var i=0
 fun ws(){while(i<s.length&&s[i].isWhitespace())i++}
 fun eat(c:Char):Boolean{ws();if(i<s.length&&s[i]==c){i++;return true};return false}
 fun parse():Double{val v=expr();ws();require(i==s.length){"Лишние символы"};require(v.isFinite()){"Число слишком большое"};return v}
 fun expr():Double{var v=term();while(true){v=when{eat('+')->v+term();eat('-')->v-term();else->return v}}}
 fun term():Double{var v=power();while(true){v=when{eat('*')->v*power();eat('/')->{val d=power();require(d!=0.0){"Деление на ноль"};v/d};eat('%')->{val d=power();require(d!=0.0){"Деление на ноль"};v%d};else->return v}}}
 fun power():Double{val v=unary();return if(eat('^'))Math.pow(v,power()) else v}
 fun unary():Double{if(eat('+'))return unary();if(eat('-'))return -unary();return atom()}
 fun atom():Double{if(eat('(')){val v=expr();require(eat(')')){"Закрой скобку"};return v};ws();val st=i;while(i<s.length&&(s[i].isDigit()||s[i]=='.'||s[i]==','))i++;if(st==i){val name=s.drop(i).takeWhile{it.isLetter()}.lowercase();i+=name.length;return when(name){"pi","π"->Math.PI;"e"->Math.E;else->error("Неизвестная функция: $name")}};return s.substring(st,i).replace(',','.').toDoubleOrNull()?:error("Некорректное число")}
}
@Composable private fun CalculatorPage(p:Palette){
 var expression by remember{mutableStateOf("")};var result by remember{mutableStateOf("0")};var error by remember{mutableStateOf("")};var history by remember{mutableStateOf(listOf<String>())}
 fun calculate(){try{val value=CalcParser(expression.replace('×','*').replace('÷','/').replace('−','-')).parse();result=if(value%1.0==0.0)value.toLong().toString() else "%.8f".format(java.util.Locale.US,value).trimEnd('0').trimEnd('.');error="";history=(listOf("$expression = $result")+history).take(15)}catch(e:Exception){error=e.message?:"Ошибка выражения"}}
 val rows=listOf(listOf("7","8","9","÷"),listOf("4","5","6","×"),listOf("1","2","3","−"),listOf("(","0",")","+"),listOf("π","e","%","^"))
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
  Text("Калькулятор",fontSize=26.sp,fontWeight=FontWeight.ExtraBold,color=p.fg)
  Text("Полные выражения · скобки · проценты · степени · π",fontSize=11.sp,color=Muted)
  Surface(color=p.panel,shape=RoundedCornerShape(22.dp),modifier=Modifier.fillMaxWidth()){Column(Modifier.padding(18.dp),horizontalAlignment=Alignment.End){Text("ВЫРАЖЕНИЕ",fontSize=10.sp,color=Muted);Text(expression.ifBlank{"0"},fontSize=24.sp,color=p.fg);Text(result,fontSize=34.sp,fontWeight=FontWeight.Bold,color=p.glow);if(error.isNotBlank())Text(error,color=Color(0xFFFF829F),fontSize=11.sp)}}
  OutlinedTextField(expression,{expression=it;error=""},modifier=Modifier.fillMaxWidth(),label={Text("Введи выражение")},singleLine=true,shape=RoundedCornerShape(14.dp))
  rows.forEach{row->Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){row.forEach{k->Surface(onClick={expression+=k},color=if(k in listOf("÷","×","−","+","%","^"))p.accent.copy(alpha=.22f) else p.panel,shape=RoundedCornerShape(13.dp),modifier=Modifier.weight(1f).height(52.dp)){Box(contentAlignment=Alignment.Center){Text(k,color=p.fg,fontSize=20.sp,fontWeight=FontWeight.SemiBold)}}}}}
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
   OutlinedButton(onClick={if(expression.isNotEmpty())expression=expression.dropLast(1)},modifier=Modifier.weight(1f)){Text("⌫")}
   OutlinedButton(onClick={expression="";error=""},modifier=Modifier.weight(1f)){Text("AC")}
   Button(onClick={calculate()},modifier=Modifier.weight(2f),colors=ButtonDefaults.buttonColors(containerColor=p.accent)){Text("=")}
  }
  if(history.isNotEmpty()){Row(verticalAlignment=Alignment.CenterVertically){Text("История",fontWeight=FontWeight.Bold,color=p.fg,modifier=Modifier.weight(1f));TextButton(onClick={history=emptyList()}){Text("Очистить")}};history.forEach{h->Surface(color=p.panel,shape=RoundedCornerShape(12.dp),modifier=Modifier.fillMaxWidth().clickable{expression=h.substringBefore(" = ");calculate()}){Text(h,color=Muted,modifier=Modifier.padding(12.dp),fontSize=12.sp)}}}
 }
}
private fun saveBots(bots:List<BotEntry>):String{val a=JSONArray();bots.forEach{a.put(JSONObject().put("id",it.chatId).put("username",it.username).put("title",it.title).put("avatar",it.avatarPath).put("userId",it.userId).put("accountId",it.accountId))};return a.toString()}
private fun loadBots(raw:String):List<BotEntry> = try{val a=JSONArray(raw);(0 until a.length()).map{val x=a.getJSONObject(it);BotEntry(x.getLong("id"),x.getString("username"),x.getString("title"),x.optString("avatar").takeIf{it.isNotBlank()&&it!="null"},x.optLong("userId"),x.optString("accountId","primary"))}}catch(_:Exception){emptyList()}

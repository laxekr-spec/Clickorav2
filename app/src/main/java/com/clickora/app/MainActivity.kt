package com.clickora.app
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private val Accent=Color(0xFF9B4DFF)
private val Bright=Color(0xFFB36BFF)
private val Muted=Color(0xFF9B96AD)
private val DarkBg=Color(0xFF090812)
private val DarkPanel=Color(0xFF171426)
private val LightBg=Color(0xFFF4F1FA)
private val LightPanel=Color.White

class MainActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState)
  val prefs=getSharedPreferences("clickora",MODE_PRIVATE)
  setContent {
   var theme by remember{mutableStateOf(prefs.getString("theme","purple")?:"purple")}
   var page by remember{mutableStateOf("Главная")}
   var bots by remember{mutableStateOf(loadBots(prefs.getString("bots","[]")?:"[]"))}
   var selected by remember{mutableLongStateOf(prefs.getLong("selected_bot",0L))}
   var botInput by remember{mutableStateOf("")}
   var messageNeedle by remember{mutableStateOf(prefs.getString("message_filter","")?:"")}
   var buttonNeedle by remember{mutableStateOf(prefs.getString("button_filter","")?:"")}
   var found by remember{mutableStateOf<List<CallbackButtonInfo>>(emptyList())}
   var status by remember{mutableStateOf("")}
   var busy by remember{mutableStateOf(false)}
   val scope=rememberCoroutineScope()
   val tg by TelegramRuntime.state.collectAsState()
   val light=theme=="light"; val bg=if(light)LightBg else if(theme=="dark") Color(0xFF101318) else DarkBg; val panel=if(light)LightPanel else if(theme=="dark") Color(0xFF1B212A) else DarkPanel
   val fg=if(light)Color(0xFF20182C) else Color(0xFFF7F2FF)
   val scheme=if(light)lightColorScheme(primary=Accent,background=bg,surface=panel,onPrimary=Color.White,onBackground=fg,onSurface=fg)
    else darkColorScheme(primary=Bright,background=bg,surface=panel,onPrimary=Color.White,onBackground=fg,onSurface=fg,secondary=Muted)
   LaunchedEffect(bots){prefs.edit().putString("bots",saveBots(bots)).apply();if(bots.none{it.chatId==selected})selected=bots.firstOrNull()?.chatId?:0L;prefs.edit().putLong("selected_bot",selected).apply()}
   LaunchedEffect(selected){prefs.edit().putLong("selected_bot",selected).apply()}
   LaunchedEffect(messageNeedle){prefs.edit().putString("message_filter",messageNeedle).apply()}
   LaunchedEffect(buttonNeedle){prefs.edit().putString("button_filter",buttonNeedle).apply()}
   LaunchedEffect(Unit){if(SecureTelegramCredentials.hasSaved(this@MainActivity))TelegramRuntime.start(this@MainActivity)}
   MaterialTheme(colorScheme=scheme){Surface(Modifier.fillMaxSize(),color=bg){
    Column(Modifier.fillMaxSize()){
     Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=16.dp),verticalAlignment=Alignment.CenterVertically){
      Box(Modifier.size(44.dp).background(Brush.linearGradient(listOf(Bright,Color(0xFF4A1AA2))),RoundedCornerShape(15.dp)),contentAlignment=Alignment.Center){Icon(Icons.Rounded.NearMe,null,tint=Color.White,modifier=Modifier.size(26.dp))}
      Spacer(Modifier.width(11.dp));Column(Modifier.weight(1f)){Text("Clickora",fontSize=21.sp,fontWeight=FontWeight.ExtraBold,color=fg);Text("TELEGRAM AUTOMATION",fontSize=9.sp,letterSpacing=1.7.sp,color=Muted)}
      Box(Modifier.size(9.dp).background(if(tg.authorized)Color(0xFF3DDC97) else Muted,CircleShape));Spacer(Modifier.width(6.dp));Text(if(tg.authorized)"Онлайн" else "Оффлайн",fontSize=11.sp,color=Muted)
     }
     Row(Modifier.fillMaxWidth().padding(horizontal=14.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){
      listOf("Главная","Боты","Сценарии","Настройки").forEach{item->
       val chosen=page==item
       Surface(onClick={page=item},color=if(chosen)Accent.copy(alpha=.18f) else panel,shape=RoundedCornerShape(12.dp),
        border=if(chosen)androidx.compose.foundation.BorderStroke(1.dp,Accent.copy(alpha=.65f)) else null,modifier=Modifier.weight(1f)){
        Text(item,Modifier.padding(vertical=11.dp),textAlign=TextAlign.Center,fontSize=10.sp,fontWeight=if(chosen)FontWeight.Bold else FontWeight.Medium,color=if(chosen)Bright else Muted,maxLines=1)
       }
      }
     }
     Spacer(Modifier.height(12.dp))
     Box(Modifier.weight(1f)) { when(page){
      "Главная"->HomePage(panel,fg,tg.status,tg.authorized,bots.size,found.size,{page="Боты"},{page="Сценарии"},{page="Настройки"})
      "Боты"->BotsPage(panel,fg,bots,selected,botInput,{botInput=it},{selected=it},{
       if(!tg.authorized)status="Сначала подключи Telegram в настройках" else {busy=true;status="Ищем бота…";scope.launch{try{val b=TelegramRuntime.addBot(botInput);if(bots.none{it.chatId==b.chatId})bots=bots+b;selected=b.chatId;botInput="";status="Бот @\${b.username} добавлен"}catch(e:Exception){status=e.message?:"Не удалось добавить бота"};busy=false}}
      },{id->bots=bots.filterNot{it.chatId==id}},busy)
      "Сценарии"->ScenarioPage(panel,fg,bots,selected,messageNeedle,buttonNeedle,found,status,busy,{selected=it},{messageNeedle=it},{buttonNeedle=it},{
       val bot=bots.firstOrNull{it.chatId==selected}
       if(bot==null)status="Сначала добавь и выбери бота" else {busy=true;status="Ищем сообщения и кнопки…";found=emptyList();scope.launch{try{found=TelegramRuntime.findCallbackButtons(bot,messageNeedle,buttonNeedle);status=if(found.isEmpty())"Подходящих callback-кнопок не найдено" else "Найдено кнопок: \${found.size}"}catch(e:Exception){status=e.message?:"Ошибка поиска"};busy=false}}
      },{button->busy=true;status="Отправляем callback…";scope.launch{try{status=TelegramRuntime.clickCallback(button)}catch(e:Exception){status=e.message?:"Не удалось нажать кнопку"};busy=false}})
      else->SettingsPage(panel,fg,theme,{theme=it;prefs.edit().putString("theme",it).apply()},SecureTelegramCredentials.load(this@MainActivity)?.first?:"",SecureTelegramCredentials.hasSaved(this@MainActivity),tg,
       {id,hash->try{if(hash.isNotBlank())SecureTelegramCredentials.save(this@MainActivity,id,hash);TelegramRuntime.start(this@MainActivity)}catch(e:Exception){status=e.message?:"Ошибка сохранения API"}},
       {startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))},{SecureTelegramCredentials.clear(this@MainActivity);status="API-данные удалены. TDLib-сессия хранится отдельно."})
     } }
     if(status.isNotBlank())Text(status,color=if(status.contains("ошиб",true)||status.contains("не удалось",true))Color(0xFFFF777F) else Bright,fontSize=11.sp,modifier=Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=7.dp))
     Text("CLICKORA • BUILD 1.2",color=Muted.copy(alpha=.65f),fontSize=9.sp,letterSpacing=1.5.sp,modifier=Modifier.align(Alignment.CenterHorizontally).padding(bottom=9.dp))
    }
   }}
  }
 }
}

@Composable private fun HomePage(panel:Color,fg:Color,status:String,connected:Boolean,botCount:Int,buttonCount:Int,onBots:()->Unit,onScenarios:()->Unit,onSettings:()->Unit){
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=18.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
  Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF4B168C),Color(0xFF1C1235),Color(0xFF11101D))),RoundedCornerShape(24.dp)).padding(20.dp)){
   Text("Управляй Telegram\nодним нажатием",color=Color.White,fontSize=24.sp,fontWeight=FontWeight.Bold);Spacer(Modifier.height(8.dp));Text(status,color=Color(0xFFD8C5F5),fontSize=12.sp);Spacer(Modifier.height(16.dp))
   Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){StatCard("Боты",botCount.toString(),Icons.Rounded.SmartToy,Modifier.weight(1f));StatCard("Callback",buttonCount.toString(),Icons.Rounded.TouchApp,Modifier.weight(1f));StatCard("TDLib",if(connected)"OK" else "—",Icons.Rounded.CloudDone,Modifier.weight(1f))}
  }
  Text("Быстрый доступ",color=fg,fontSize=17.sp,fontWeight=FontWeight.Bold)
  ActionCard(panel,Icons.Rounded.SmartToy,"Мои боты","Добавить, выбрать или удалить бота",onBots)
  ActionCard(panel,Icons.Rounded.Tune,"Сценарии","Найти сообщение и нажать inline-кнопку",onScenarios)
  ActionCard(panel,Icons.Rounded.Palette,"Внешний вид","Настроить тему приложения",onSettings)
  if(!connected)Text("Для работы с ботами сначала подключи Telegram в разделе «Настройки».",color=Muted,fontSize=12.sp)
 }
}
@Composable private fun StatCard(label:String,value:String,icon:androidx.compose.ui.graphics.vector.ImageVector,modifier:Modifier){
 Column(modifier.background(Color.White.copy(alpha=.09f),RoundedCornerShape(15.dp)).padding(11.dp)){Icon(icon,null,tint=Color(0xFFD5A9FF),modifier=Modifier.size(18.dp));Spacer(Modifier.height(6.dp));Text(value,color=Color.White,fontWeight=FontWeight.Bold,fontSize=18.sp);Text(label,color=Color(0xFFD8C5F5),fontSize=10.sp)}
}
@Composable private fun ActionCard(panel:Color,icon:androidx.compose.ui.graphics.vector.ImageVector,title:String,subtitle:String,onClick:()->Unit){
 Surface(onClick=onClick,color=panel,shape=RoundedCornerShape(18.dp),modifier=Modifier.fillMaxWidth()){Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically){Icon(icon,null,tint=Bright,modifier=Modifier.size(25.dp));Spacer(Modifier.width(13.dp));Column(Modifier.weight(1f)){Text(title,fontWeight=FontWeight.SemiBold);Text(subtitle,color=Muted,fontSize=11.sp)};Icon(Icons.Rounded.ChevronRight,null,tint=Muted)}}
}
@Composable private fun BotsPage(panel:Color,fg:Color,bots:List<BotEntry>,selected:Long,input:String,onInput:(String)->Unit,onSelect:(Long)->Unit,onAdd:()->Unit,onRemove:(Long)->Unit,busy:Boolean){
 Column(Modifier.fillMaxSize().padding(horizontal=18.dp),verticalArrangement=Arrangement.spacedBy(11.dp)){
  Text("Управление ботами",color=fg,fontSize=22.sp,fontWeight=FontWeight.Bold)
  Text("Добавляй публичных Telegram-ботов по username. Можно хранить несколько и переключаться между ними.",color=Muted,fontSize=12.sp)
  OutlinedTextField(input,onInput,modifier=Modifier.fillMaxWidth(),label={Text("@username бота")},leadingIcon={Icon(Icons.Rounded.Search,null)},singleLine=true,shape=RoundedCornerShape(15.dp))
  Button(onClick=onAdd,enabled=input.isNotBlank()&&!busy,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Accent),shape=RoundedCornerShape(14.dp)){if(busy)CircularProgressIndicator(Modifier.size(17.dp),color=Color.White,strokeWidth=2.dp) else Icon(Icons.Rounded.Add,null);Spacer(Modifier.width(8.dp));Text("Добавить бота")}
  Text("Сохранённые боты · \${bots.size}",color=fg,fontWeight=FontWeight.Bold)
  if(bots.isEmpty())Text("Пока нет ботов. Добавь первого по его username.",color=Muted,fontSize=12.sp)
  LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.weight(1f)){items(bots,key={it.chatId}){bot->
   Surface(color=panel,shape=RoundedCornerShape(16.dp),modifier=Modifier.fillMaxWidth()){Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){
    Box(Modifier.size(38.dp).background(Accent.copy(alpha=.18f),CircleShape),contentAlignment=Alignment.Center){Icon(Icons.Rounded.SmartToy,null,tint=Bright)}
    Spacer(Modifier.width(10.dp));Column(Modifier.weight(1f)){Text(bot.title,fontWeight=FontWeight.SemiBold);Text("@\${bot.username}",color=Muted,fontSize=11.sp)}
    if(selected==bot.chatId)Icon(Icons.Rounded.CheckCircle,null,tint=Color(0xFF49D69B)) else TextButton(onClick={onSelect(bot.chatId)}){Text("Выбрать",color=Bright)}
    IconButton(onClick={onRemove(bot.chatId)}){Icon(Icons.Rounded.DeleteOutline,null,tint=Muted)}
   }}
  }}
 }
}
@Composable private fun ScenarioPage(panel:Color,fg:Color,bots:List<BotEntry>,selected:Long,messageNeedle:String,buttonNeedle:String,found:List<CallbackButtonInfo>,status:String,busy:Boolean,onBot:(Long)->Unit,onMessage:(String)->Unit,onButton:(String)->Unit,onScan:()->Unit,onClick:(CallbackButtonInfo)->Unit){
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=18.dp),verticalArrangement=Arrangement.spacedBy(11.dp)){
  Text("Редактор сценария",color=fg,fontSize=22.sp,fontWeight=FontWeight.Bold)
  Text("Выбери бота, задай условие по тексту сообщения и имя callback-кнопки.",color=Muted,fontSize=12.sp)
  Text("Бот",color=fg,fontWeight=FontWeight.SemiBold)
  if(bots.isEmpty())Text("Сначала добавь бота во вкладке «Боты».",color=Muted) else bots.forEach{FilterChip(selected=selected==it.chatId,onClick={onBot(it.chatId)},label={Text("@\${it.username}")},leadingIcon={Icon(Icons.Rounded.SmartToy,null)})}
  OutlinedTextField(messageNeedle,onMessage,modifier=Modifier.fillMaxWidth(),label={Text("Текст сообщения (необязательно)")},placeholder={Text("Например: Доступна награда")},shape=RoundedCornerShape(14.dp))
  OutlinedTextField(buttonNeedle,onButton,modifier=Modifier.fillMaxWidth(),label={Text("Текст callback-кнопки")},placeholder={Text("Например: Получить")},shape=RoundedCornerShape(14.dp))
  Button(onClick=onScan,enabled=bots.isNotEmpty()&&!busy,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Accent),shape=RoundedCornerShape(14.dp)){Icon(Icons.Rounded.Radar,null);Spacer(Modifier.width(8.dp));Text("Найти сообщения и кнопки")}
  if(status.isNotBlank())Text(status,color=Bright,fontSize=12.sp)
  Text("Найденные callback-кнопки · \${found.size}",color=fg,fontWeight=FontWeight.Bold)
  found.forEach{b->Surface(color=panel,shape=RoundedCornerShape(15.dp),modifier=Modifier.fillMaxWidth()){Column(Modifier.padding(13.dp)){Text(b.buttonText,fontWeight=FontWeight.Bold,color=fg);Text(b.messageText.ifBlank{"Сообщение без текста"},color=Muted,fontSize=11.sp,maxLines=2);Spacer(Modifier.height(8.dp));Button(onClick={onClick(b)},enabled=!busy,colors=ButtonDefaults.buttonColors(containerColor=Color(0xFF3C9C79)),shape=RoundedCornerShape(12.dp),modifier=Modifier.fillMaxWidth()){Icon(Icons.Rounded.TouchApp,null);Spacer(Modifier.width(7.dp));Text("Нажать callback")}}}}
  Text("Действие выполняется через TDLib GetCallbackQueryAnswer. URL, оплаты и Web App не запускаются этим действием.",color=Muted,fontSize=10.sp)
 }
}
@Composable private fun SettingsPage(panel:Color,fg:Color,theme:String,onTheme:(String)->Unit,apiId:String,credentialsSaved:Boolean,tg:TelegramUiState,onSaveApi:(String,String)->Unit,onAccessibility:()->Unit,onDeleteApi:()->Unit){
 var id by remember(apiId){mutableStateOf(apiId)};var hash by remember{mutableStateOf("")};var phone by remember{mutableStateOf("")};var code by remember{mutableStateOf("")};var password by remember{mutableStateOf("")}
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=18.dp),verticalArrangement=Arrangement.spacedBy(11.dp)){
  Text("Настройки",color=fg,fontSize=22.sp,fontWeight=FontWeight.Bold);Text("Оформление",color=fg,fontWeight=FontWeight.SemiBold)
  Row(horizontalArrangement=Arrangement.spacedBy(6.dp),modifier=Modifier.fillMaxWidth()){listOf("purple" to "Фиолетовая","dark" to "Графит","light" to "Светлая").forEach{(key,label)->FilterChip(selected=theme==key,onClick={onTheme(key)},label={Text(label,fontSize=10.sp)})}}
  Text("Подключение Telegram",color=fg,fontWeight=FontWeight.SemiBold);Text(tg.status,color=if(tg.authorized)Color(0xFF3DBD88) else Muted,fontSize=12.sp)
  OutlinedTextField(id,{id=it.filter(Char::isDigit)},modifier=Modifier.fillMaxWidth(),label={Text("Telegram API ID")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),singleLine=true,shape=RoundedCornerShape(14.dp))
  OutlinedTextField(hash,{hash=it.trim()},modifier=Modifier.fillMaxWidth(),label={Text(if(credentialsSaved)"API Hash · оставь пустым для сохранённого" else "Telegram API Hash")},visualTransformation=PasswordVisualTransformation(),singleLine=true,shape=RoundedCornerShape(14.dp))
  Button(onClick={onSaveApi(id,hash);hash=""},enabled=id.isNotBlank()&&(hash.isNotBlank()||credentialsSaved),modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Accent),shape=RoundedCornerShape(14.dp)){Text("Сохранить и подключить")}
  if(tg.needsPhone){OutlinedTextField(phone,{phone=it},modifier=Modifier.fillMaxWidth(),label={Text("Номер телефона")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Phone),shape=RoundedCornerShape(14.dp));Button(onClick={TelegramRuntime.submitPhone(phone)},enabled=phone.isNotBlank(),modifier=Modifier.fillMaxWidth()){Text("Получить код")}}
  if(tg.needsCode){OutlinedTextField(code,{code=it.filter(Char::isDigit)},modifier=Modifier.fillMaxWidth(),label={Text("Код Telegram")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),shape=RoundedCornerShape(14.dp));Button(onClick={TelegramRuntime.submitCode(code)},enabled=code.isNotBlank(),modifier=Modifier.fillMaxWidth()){Text("Подтвердить код")}}
  if(tg.needsPassword){OutlinedTextField(password,{password=it},modifier=Modifier.fillMaxWidth(),label={Text("Пароль 2FA")},visualTransformation=PasswordVisualTransformation(),shape=RoundedCornerShape(14.dp));Button(onClick={TelegramRuntime.submitPassword(password);password=""},enabled=password.isNotBlank(),modifier=Modifier.fillMaxWidth()){Text("Войти")}}
  if(credentialsSaved)TextButton(onClick=onDeleteApi){Text("Удалить сохранённые API-данные",color=Muted)}
  HorizontalDivider(color=Muted.copy(alpha=.25f));Text("Служба доступности",color=fg,fontWeight=FontWeight.SemiBold);Text("Нужна только для локального распознавания текста и касаний в других приложениях.",color=Muted,fontSize=11.sp)
  OutlinedButton(onClick=onAccessibility,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(14.dp)){Icon(Icons.Rounded.AccessibilityNew,null);Spacer(Modifier.width(8.dp));Text("Открыть настройки Android")}
  Text("API Hash хранится в Android Keystore. Локальная TDLib-сессия хранится отдельно в каталоге приложения.",color=Muted,fontSize=10.sp)
 }
}
private fun saveBots(bots:List<BotEntry>):String{val a=JSONArray();bots.forEach{a.put(JSONObject().put("id",it.chatId).put("username",it.username).put("title",it.title))};return a.toString()}
private fun loadBots(raw:String):List<BotEntry> = try{val a=JSONArray(raw);(0 until a.length()).map{val x=a.getJSONObject(it);BotEntry(x.getLong("id"),x.getString("username"),x.getString("title"))}}catch(_:Exception){emptyList()}

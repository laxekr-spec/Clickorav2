package com.clickora.app
import android.content.Context
import io.github.tdlibandroid.ktx.TdClient
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.drinkless.tdlib.TdApi
import java.io.File

data class TelegramUiState(val status:String="Не подключено",val needsPhone:Boolean=false,val needsCode:Boolean=false,val needsPassword:Boolean=false,val authorized:Boolean=false)
data class BotEntry(val chatId:Long,val username:String,val title:String)
data class CallbackButtonInfo(val chatId:Long,val messageId:Long,val messageText:String,val buttonText:String,val payload:ByteArray)

object TelegramRuntime {
 private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
 private val mutableState=MutableStateFlow(TelegramUiState())
 val state:StateFlow<TelegramUiState> = mutableState.asStateFlow()
 @Volatile private var client:TdClient?=null
 @Synchronized fun start(context:Context) {
  if(client!=null)return
  val credentials=SecureTelegramCredentials.load(context)
  if(credentials==null){mutableState.value=TelegramUiState(status="Сначала сохрани API ID и API Hash");return}
  val apiId=credentials.first.toIntOrNull()
  if(apiId==null){mutableState.value=TelegramUiState(status="Некорректный API ID");return}
  try {
   System.loadLibrary("tdjni")
   val td=TdClient(filesDir=File(context.applicationContext.filesDir,"tdlib").absolutePath,verbosityLevel=1,apiId=apiId,apiHash=credentials.second)
   client=td
   mutableState.value=TelegramUiState(status="Подключаемся к Telegram…")
   scope.launch { td.updates.collect { u -> if(u is TdApi.UpdateAuthorizationState) when(u.authorizationState) {
    is TdApi.AuthorizationStateWaitPhoneNumber -> mutableState.value=TelegramUiState(status="Введите номер телефона",needsPhone=true)
    is TdApi.AuthorizationStateWaitCode -> mutableState.value=TelegramUiState(status="Введите код из Telegram",needsCode=true)
    is TdApi.AuthorizationStateWaitPassword -> mutableState.value=TelegramUiState(status="Введите пароль двухэтапной проверки",needsPassword=true)
    is TdApi.AuthorizationStateReady -> mutableState.value=TelegramUiState(status="Telegram подключён",authorized=true)
    is TdApi.AuthorizationStateLoggingOut -> mutableState.value=TelegramUiState(status="Выход из Telegram…")
    is TdApi.AuthorizationStateClosing -> mutableState.value=TelegramUiState(status="Закрываем соединение…")
    is TdApi.AuthorizationStateClosed -> {client=null;mutableState.value=TelegramUiState(status="Соединение закрыто")}
   } } }
   scope.launch(Dispatchers.IO){try{td.init()}catch(e:Exception){mutableState.value=TelegramUiState(status=e.message?:"Ошибка запуска TDLib")}}
  } catch(e:Throwable){client=null;mutableState.value=TelegramUiState(status=e.message?:"Не удалось загрузить TDLib")}
 }
 fun submitPhone(phone:String)=send(TdApi.SetAuthenticationPhoneNumber(phone.trim(),null))
 fun submitCode(code:String)=send(TdApi.CheckAuthenticationCode(code.trim()))
 fun submitPassword(password:String)=send(TdApi.CheckAuthenticationPassword(password))
 suspend fun addBot(raw:String):BotEntry {
  val td=requireClient(); val username=raw.trim().removePrefix("@")
  require(username.matches(Regex("[A-Za-z0-9_]{5,32}"))){"Укажи корректный username, например @example_bot"}
  val chat=td.send(TdApi.SearchPublicChat(username)) as? TdApi.Chat ?: error("Telegram не нашёл этот аккаунт")
  val privateChat=chat.type as? TdApi.ChatTypePrivate ?: error("Это не личный чат с ботом")
  val user=td.send(TdApi.GetUser(privateChat.userId)) as? TdApi.User ?: error("Не удалось получить профиль")
  if(user.type !is TdApi.UserTypeBot) error("@$username не является ботом")
  return BotEntry(chat.id,username,chat.title.ifBlank{user.firstName})
 }
 suspend fun findCallbackButtons(bot:BotEntry,messageNeedle:String,buttonNeedle:String):List<CallbackButtonInfo>{
  val td=requireClient()
  val history=td.send(TdApi.GetChatHistory(bot.chatId,0L,0,40,false)) as? TdApi.Messages ?: return emptyList()
  val mf=messageNeedle.trim(); val bf=buttonNeedle.trim()
  return history.messages.flatMap { m ->
   val text=when(val c=m.content){
    is TdApi.MessageText -> c.text.text
    is TdApi.MessagePhoto -> c.caption.text
    is TdApi.MessageVideo -> c.caption.text
    is TdApi.MessageDocument -> c.caption.text
    else -> ""
   }
   if(mf.isNotEmpty()&&!text.contains(mf,true)) return@flatMap emptyList()
   val markup=m.replyMarkup as? TdApi.ReplyMarkupInlineKeyboard ?: return@flatMap emptyList()
   markup.rows.flatMap { row -> row.filter { b ->
    b.type is TdApi.InlineKeyboardButtonTypeCallback && (bf.isEmpty()||b.text.contains(bf,true))
   }.map { b -> CallbackButtonInfo(m.chatId,m.id.toLong(),text,b.text,(b.type as TdApi.InlineKeyboardButtonTypeCallback).data) } }
  }
 }
 suspend fun clickCallback(button:CallbackButtonInfo):String {
  val answer=requireClient().send(TdApi.GetCallbackQueryAnswer(button.chatId,button.messageId,TdApi.CallbackQueryPayloadData(button.payload))) as? TdApi.CallbackQueryAnswer
  return answer?.text?.takeIf{it.isNotBlank()} ?: "Callback отправлен Telegram"
 }
 private fun requireClient():TdClient { check(mutableState.value.authorized){"Сначала авторизуйся в Telegram"};return client?:error("TDLib ещё не запущена") }
 private fun send(request:TdApi.Function<*>) {
  val td=client ?: run{mutableState.value=TelegramUiState(status="Сначала подключите TDLib");return}
  scope.launch(Dispatchers.IO){try{@Suppress("UNCHECKED_CAST") td.send(request as TdApi.Function<TdApi.Object>)}catch(e:Exception){mutableState.value=mutableState.value.copy(status=e.message?:"Telegram отклонил запрос")}}
 }
}

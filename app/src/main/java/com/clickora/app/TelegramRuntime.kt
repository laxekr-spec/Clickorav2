package com.clickora.app
import android.content.Context
import io.github.tdlibandroid.ktx.TdClient
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.drinkless.tdlib.TdApi
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class TelegramUiState(val status:String="Не подключено",val needsPhone:Boolean=false,val needsCode:Boolean=false,val needsPassword:Boolean=false,val authorized:Boolean=false)
data class TelegramAccount(val accountId:String,val telegramId:Long=0L,val firstName:String="",val lastName:String="",val username:String="",val phoneNumber:String="",val photoPath:String?=null,val status:String="Не подключено",val needsPhone:Boolean=false,val needsCode:Boolean=false,val needsPassword:Boolean=false,val authorized:Boolean=false) {
 val displayName:String get()=listOf(firstName,lastName).filter{it.isNotBlank()}.joinToString(" ").ifBlank{"Telegram аккаунт"}
}
data class BotEntry(val chatId:Long,val username:String,val title:String,val avatarPath:String?=null,val userId:Long=0L,val accountId:String="primary")
data class CallbackButtonInfo(val chatId:Long,val messageId:Long,val messageText:String,val buttonText:String,val payload:ByteArray,val accountId:String="")
data class ChatMessage(val accountId:String,val chatId:Long,val messageId:Long,val text:String,val outgoing:Boolean,val date:Int,val buttons:List<String> = emptyList(),val imagePath:String?=null)
private data class AccountSession(val id:String,val client:TdClient,val state:MutableStateFlow<TelegramUiState> = MutableStateFlow(TelegramUiState(status="Подключаемся…")),var profile:TelegramAccount=TelegramAccount(id),var avatarFileId:Int=0)

object TelegramRuntime {
 private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
 private val sessions=ConcurrentHashMap<String,AccountSession>()
 private val mutableState=MutableStateFlow(TelegramUiState())
 val state:StateFlow<TelegramUiState> = mutableState.asStateFlow()
 private val mutableAccounts=MutableStateFlow<List<TelegramAccount>>(emptyList())
 val accounts:StateFlow<List<TelegramAccount>> = mutableAccounts.asStateFlow()
 private val mutableActive=MutableStateFlow("primary")
 val activeAccountId:StateFlow<String> = mutableActive.asStateFlow()
 private val incoming=MutableSharedFlow<ChatMessage>(extraBufferCapacity=256)
 val incomingMessages:SharedFlow<ChatMessage> = incoming.asSharedFlow()

 @Synchronized fun start(context:Context) {
  val prefs=context.getSharedPreferences("clickora_accounts",Context.MODE_PRIVATE)
  val ids=prefs.getStringSet("account_ids",setOf("primary"))?.toList().orEmpty().ifEmpty{listOf("primary")}
  ids.forEach{if(!sessions.containsKey(it))startAccount(context,it)}
  mutableActive.value=prefs.getString("active_account","primary")?:"primary"
  publishActive()
 }
 fun addAccount(context:Context):String {
  val id=UUID.randomUUID().toString()
  val prefs=context.getSharedPreferences("clickora_accounts",Context.MODE_PRIVATE)
  val ids=prefs.getStringSet("account_ids",setOf("primary"))?.toMutableSet()?:mutableSetOf("primary")
  ids.add(id);prefs.edit().putStringSet("account_ids",ids).putString("active_account",id).apply()
  mutableActive.value=id;startAccount(context,id);publishActive();return id
 }
 fun switchAccount(context:Context,id:String) {
  require(sessions.containsKey(id)){"Аккаунт ещё не запущен"}
  mutableActive.value=id
  context.getSharedPreferences("clickora_accounts",Context.MODE_PRIVATE).edit().putString("active_account",id).apply()
  publishActive()
 }
 fun removeAccount(context:Context,id:String) {
  val s=sessions.remove(id)?:return
  scope.launch{try{s.client.send(TdApi.LogOut())}catch(_:Exception){}}
  val prefs=context.getSharedPreferences("clickora_accounts",Context.MODE_PRIVATE)
  val ids=prefs.getStringSet("account_ids",setOf("primary"))?.toMutableSet()?:mutableSetOf("primary")
  ids.remove(id);if(ids.isEmpty())ids.add("primary")
  val next=ids.first();prefs.edit().putStringSet("account_ids",ids).putString("active_account",next).apply()
  mutableActive.value=next;publishActive()
 }
 private fun startAccount(context:Context,id:String) {
  val credentials=SecureTelegramCredentials.load(context)
  if(credentials==null){if(id==mutableActive.value)mutableState.value=TelegramUiState(status="Сначала сохрани API ID и API Hash");return}
  val apiId=credentials.first.toIntOrNull()
  if(apiId==null){mutableState.value=TelegramUiState(status="Некорректный API ID");return}
  try {
   val dir=File(context.applicationContext.filesDir,if(id=="primary")"tdlib" else "tdlib/accounts/$id").apply{mkdirs()}
   val td=TdClient(filesDir=dir.absolutePath,verbosityLevel=1,apiId=apiId,apiHash=credentials.second)
   val s=AccountSession(id,td);sessions[id]=s
   scope.launch {
    try {
     td.updates.collect { u ->
      when(u) {
       is TdApi.UpdateAuthorizationState -> handleAuthorization(s,u.authorizationState)
       is TdApi.UpdateNewMessage -> {val m=u.message;incoming.emit(toChatMessage(s,m,false));if(m.content is TdApi.MessagePhoto)scope.launch{try{val enriched=toChatMessage(s,m,true);if(enriched.imagePath!=null)incoming.emit(enriched)}catch(_:Exception){}}}
       is TdApi.UpdateMessageContent -> refreshMessageEvent(s,u.chatId,u.messageId)
       is TdApi.UpdateMessageEdited -> refreshMessageEvent(s,u.chatId,u.messageId)
       is TdApi.UpdateMessageReplyMarkup -> refreshMessageEvent(s,u.chatId,u.messageId)
        is TdApi.UpdateFile -> if(u.file.id==s.avatarFileId&&u.file.local.isDownloadingCompleted){s.profile=s.profile.copy(photoPath=u.file.local.path);publishAccounts()}
      }
     }
    } catch(e:Exception){s.state.value=TelegramUiState(status=e.message?:"Поток TDLib завершился");publishAccounts();publishActive()}
   }
   scope.launch {try{td.init()}catch(e:Throwable){s.state.value=TelegramUiState(status=e.message?:"Ошибка запуска TDLib");publishAccounts();publishActive()}}
  } catch(e:Throwable){if(id==mutableActive.value)mutableState.value=TelegramUiState(status=e.message?:"Не удалось загрузить TDLib")}
 }
 private suspend fun handleAuthorization(s:AccountSession,a:TdApi.AuthorizationState) {
  s.state.value=when(a){
   is TdApi.AuthorizationStateWaitPhoneNumber->TelegramUiState("Введите номер телефона",needsPhone=true)
   is TdApi.AuthorizationStateWaitCode->TelegramUiState("Введите код из Telegram",needsCode=true)
   is TdApi.AuthorizationStateWaitPassword->TelegramUiState("Введите пароль двухэтапной проверки",needsPassword=true)
   is TdApi.AuthorizationStateReady->TelegramUiState("Telegram подключён",authorized=true)
   is TdApi.AuthorizationStateLoggingOut->TelegramUiState("Выход из Telegram…")
   is TdApi.AuthorizationStateClosing->TelegramUiState("Закрываем соединение…")
   is TdApi.AuthorizationStateClosed->TelegramUiState("Соединение закрыто")
   else->TelegramUiState("Подготавливаем Telegram…")
  }
  if(a is TdApi.AuthorizationStateReady)loadProfile(s)
  publishAccounts();publishActive()
 }
 private suspend fun loadProfile(s:AccountSession) {
  try {
   val me=s.client.send(TdApi.GetMe()) as TdApi.User
   s.profile=TelegramAccount(s.id,me.id,me.firstName,me.lastName,me.usernames?.activeUsernames?.firstOrNull().orEmpty(),me.phoneNumber,status="Telegram подключён",authorized=true)
   publishAccounts()
   val photo=me.profilePhoto?.small
   if(photo!=null){s.avatarFileId=photo.id;val path=downloadFile(s.client,photo.id);if(path!=null){s.profile=s.profile.copy(photoPath=path);publishAccounts()}}
  }catch(e:Exception){s.state.value=TelegramUiState(status="Профиль: \${e.message}",authorized=true);publishActive()}
 }
 private suspend fun downloadFile(client:TdClient,fileId:Int):String? {
  var file=client.send(TdApi.DownloadFile(fileId,32,0,0,true)) as? TdApi.File?:return null
  repeat(40){
   if(file.local.isDownloadingCompleted&&file.local.path.isNotBlank())return file.local.path
   delay(250)
   file=client.send(TdApi.GetFile(fileId)) as? TdApi.File?:return null
  }
  return file.local.path.takeIf{file.local.isDownloadingCompleted&&it.isNotBlank()}
 }
 private fun publishAccounts(){mutableAccounts.value=sessions.values.map{it.profile}.sortedBy{it.accountId}}
 private fun publishActive(){mutableState.value=sessions[mutableActive.value]?.state?.value?:TelegramUiState(status="Аккаунт ещё не подключён");publishAccounts()}
 fun submitPhone(phone:String,accountId:String=mutableActive.value)=send(accountId,TdApi.SetAuthenticationPhoneNumber(phone.trim(),null))
 fun submitCode(code:String,accountId:String=mutableActive.value)=send(accountId,TdApi.CheckAuthenticationCode(code.trim()))
 fun submitPassword(password:String,accountId:String=mutableActive.value)=send(accountId,TdApi.CheckAuthenticationPassword(password))
 suspend fun addBot(raw:String,accountId:String=mutableActive.value):BotEntry {
  val td=requireClient(accountId);val username=raw.trim().removePrefix("@")
  require(username.matches(Regex("[A-Za-z0-9_]{5,32}"))){"Укажи корректный username"}
  val chat=td.send(TdApi.SearchPublicChat(username)) as? TdApi.Chat?:error("Telegram не нашёл этого бота. Проверь username и попробуй снова.")
  val pc=chat.type as? TdApi.ChatTypePrivate?:error("Это не личный чат с ботом")
  val user=td.send(TdApi.GetUser(pc.userId)) as? TdApi.User?:error("Не удалось получить профиль бота")
  if(user.type !is TdApi.UserTypeBot)error("Это не Telegram-бот")
  td.send(TdApi.OpenChat(chat.id))
  val avatar=user.profilePhoto?.small?.let{downloadFile(td,it.id)}
  return BotEntry(chat.id,username,chat.title.ifBlank{user.firstName},avatar,user.id,accountId)
 }
 suspend fun findCallbackButtons(bot:BotEntry,messageNeedle:String,buttonNeedle:String,accountId:String=mutableActive.value):List<CallbackButtonInfo>{
  val history=requireClient(accountId).send(TdApi.GetChatHistory(bot.chatId,0L,0,40,false)) as? TdApi.Messages?:return emptyList()
  return history.messages.flatMap{m->val t=messageText(m);if(messageNeedle.isNotBlank()&&!t.contains(messageNeedle,true))emptyList() else callbackButtons(accountId,m).filter{buttonNeedle.isBlank()||it.buttonText.contains(buttonNeedle,true)}}
 }
 suspend fun callbackButtons(accountId:String,m:TdApi.Message):List<CallbackButtonInfo>{
  val markup=m.replyMarkup as? TdApi.ReplyMarkupInlineKeyboard?:return emptyList()
  return markup.rows.flatMap{row->row.filter{it.type is TdApi.InlineKeyboardButtonTypeCallback}.map{b->CallbackButtonInfo(m.chatId,m.id,messageText(m),b.text,(b.type as TdApi.InlineKeyboardButtonTypeCallback).data,accountId)}}
 }
 suspend fun clickCallbackForMessage(accountId:String,chatId:Long,messageId:Long,buttonText:String):String {
  val message=getMessage(accountId,chatId,messageId)?:error("Сообщение уже недоступно")
  val button=callbackButtons(accountId,message).firstOrNull{it.buttonText==buttonText}?:error("Callback-кнопка больше не доступна")
  return clickCallback(button)
 }
 suspend fun clickCallback(b:CallbackButtonInfo):String {
  val a=requireClient(b.accountId.ifBlank{mutableActive.value}).send(TdApi.GetCallbackQueryAnswer(b.chatId,b.messageId,TdApi.CallbackQueryPayloadData(b.payload))) as? TdApi.CallbackQueryAnswer
  return when {a==null->"TDLib не вернула ответ callback";a.url.isNotBlank()->"Callback принят. Бот вернул ссылку: "+a.url;a.text.isNotBlank()->if(a.showAlert)"Ответ бота: "+a.text else "Ответ бота: "+a.text;else->"Telegram принял callback; бот не прислал текстовый ответ"}
 }
 suspend fun chatHistory(chatId:Long,accountId:String=mutableActive.value,limit:Int=60):List<ChatMessage>{
  val session=sessions[accountId]?:error("Telegram аккаунт не подключён")
  check(session.state.value.authorized){"Сначала авторизуйся в Telegram"}
  val h=session.client.send(TdApi.GetChatHistory(chatId,0L,0,limit.coerceIn(1,100),false)) as? TdApi.Messages?:return emptyList()
  return h.messages.reversed().map{toChatMessage(session,it,true)}
 }
 suspend fun awaitReady(accountId:String,timeoutMs:Long=30000):Boolean {
  val session=sessions[accountId]?:return false
  return withTimeoutOrNull(timeoutMs){session.state.first{it.authorized};true}?:false
 }
 suspend fun recentMessages(accountId:String,chatId:Long,limit:Int=30):List<TdApi.Message>{
  val h=requireClient(accountId).send(TdApi.GetChatHistory(chatId,0L,0,limit.coerceIn(1,100),false)) as? TdApi.Messages?:return emptyList()
  return h.messages.toList()
 }
 suspend fun getMessage(accountId:String,chatId:Long,messageId:Long):TdApi.Message?=requireClient(accountId).send(TdApi.GetMessage(chatId,messageId)) as? TdApi.Message
 suspend fun resolveMessageLink(accountId:String,url:String,expectedChatId:Long):ChatMessage {
  require(url.startsWith("https://t.me/")||url.startsWith("http://t.me/")||url.startsWith("tg://")){"Вставь ссылку Telegram на конкретное сообщение"}
  val session=sessions[accountId]?:error("Telegram аккаунт не подключён")
  check(session.state.value.authorized){"Сначала авторизуйся в Telegram"}
  val info=session.client.send(TdApi.GetMessageLinkInfo(url.trim())) as? TdApi.MessageLinkInfo?:error("Telegram не смог распознать ссылку")
  require(info.chatId==expectedChatId){"Ссылка ведёт не в выбранный чат. Выбери сообщение именно из этого бота."}
  val message=info.message?:error("Сообщение по ссылке не найдено или недоступно этому аккаунту")
  require(message.chatId==expectedChatId){"Ссылка ведёт в другой чат"}
  require(callbackButtons(accountId,message).isNotEmpty()){"В выбранном сообщении нет callback-кнопок"}
  return toChatMessage(session,message,false)
 }
 suspend fun getChatMessage(accountId:String,chatId:Long,messageId:Long):ChatMessage? {
  val session=sessions[accountId]?:return null
  val message=getMessage(accountId,chatId,messageId)?:return null
  return toChatMessage(session,message,false)
 }
 suspend fun sendText(chatId:Long,text:String,accountId:String=mutableActive.value){
  require(text.isNotBlank()){"Сообщение пустое"}
  val content=TdApi.InputMessageText(TdApi.FormattedText(text.trim(),emptyArray()),null,true)
  requireClient(accountId).send(TdApi.SendMessage(chatId,null,null,null,null,content))
 }
 private suspend fun refreshMessageEvent(s:AccountSession,chatId:Long,messageId:Long){
  try{val m=s.client.send(TdApi.GetMessage(chatId,messageId)) as? TdApi.Message?:return;incoming.emit(toChatMessage(s,m))}catch(_:Exception){}
 }
 private suspend fun toChatMessage(s:AccountSession,m:TdApi.Message,loadImage:Boolean=true):ChatMessage=toChatMessage(s.client,s.id,m,loadImage)
 private suspend fun toChatMessage(client:TdClient,accountId:String,m:TdApi.Message,loadImage:Boolean=true):ChatMessage {
  val imageId=when(val c=m.content){
   is TdApi.MessagePhoto->c.photo.sizes.maxByOrNull{it.width.toLong()*it.height.toLong()}?.photo?.id
   is TdApi.MessageDocument->if(c.document.mimeType.startsWith("image/"))c.document.document.id else null
   is TdApi.MessageAnimation->c.animation.animation.id
   else->null
  }
  val path=if(loadImage)imageId?.let{downloadFile(client,it)} else null
  return ChatMessage(accountId,m.chatId,m.id,messageText(m),m.isOutgoing,m.date,callbackLabels(m),path)
 }
 private fun messageText(m:TdApi.Message):String=when(val c=m.content){
  is TdApi.MessageText->c.text.text
  is TdApi.MessagePhoto->c.caption.text
  is TdApi.MessageVideo->c.caption.text
  is TdApi.MessageDocument->c.caption.text
  is TdApi.MessageAnimation->c.caption.text
  else->""
 }
 private fun callbackLabels(m:TdApi.Message):List<String>{val r=m.replyMarkup as? TdApi.ReplyMarkupInlineKeyboard?:return emptyList();return r.rows.flatMap{row->row.filter{it.type is TdApi.InlineKeyboardButtonTypeCallback}.map{it.text}}}
 private fun requireClient(id:String):TdClient{val s=sessions[id]?:error("Telegram аккаунт не подключён");check(s.state.value.authorized){"Сначала авторизуйся в Telegram"};return s.client}
 private fun send(id:String,request:TdApi.Function<*>){
  val s=sessions[id]?:run{mutableState.value=TelegramUiState(status="Сначала подключите TDLib");return}
  scope.launch{try{@Suppress("UNCHECKED_CAST") s.client.send(request as TdApi.Function<TdApi.Object>)}catch(e:Exception){s.state.value=s.state.value.copy(status=e.message?:"Telegram отклонил запрос");publishActive()}}
 }
}

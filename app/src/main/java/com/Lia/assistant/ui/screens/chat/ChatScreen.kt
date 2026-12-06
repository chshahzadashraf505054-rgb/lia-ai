package com.Lia.assistant.ui.screens.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.Lia.assistant.data.ApiKeyStore
import com.Lia.assistant.data.NovaAppState
import com.Lia.assistant.forge.ForgeController
import com.Lia.assistant.forge.ForgeIntent
import com.Lia.assistant.ui.components.ChatMessage
import com.Lia.assistant.ui.components.NovaEmptyState
import com.Lia.assistant.ui.components.NovaMessageBubble
import com.Lia.assistant.ui.components.NovaOrbState
import com.Lia.assistant.ui.fx.LiaOrb3D
import com.Lia.assistant.ui.theme.LocalBottomBarInset
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.LocalNovaReducedMotion
import com.Lia.assistant.ui.theme.NovaShapes
import com.Lia.assistant.ui.theme.NovaSpacing
import com.Lia.assistant.ui.theme.depthSurface
import com.Lia.assistant.voice.ChatPromptBuilder
import com.Lia.assistant.voice.ChatReplyResult
import com.Lia.assistant.voice.ChatTurn
import com.Lia.assistant.voice.GeminiTextClient
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

@Composable
fun ChatScreen(
  appState: NovaAppState,
  initialPrompt: String? = null,
  onBack: () -> Unit,
  onOpenForge: () -> Unit,
) {
  val ctx = LocalContext.current
  val colors = LocalNovaColors.current
  val reducedMotion = LocalNovaReducedMotion.current
  val bottomInset = LocalBottomBarInset.current
  val scope = rememberCoroutineScope()

  val messages = remember { mutableStateListOf<ChatMessage>() }
  var input by remember { mutableStateOf("") }
  var isTyping by remember { mutableStateOf(false) }
  var lastUserPrompt by remember { mutableStateOf<String?>(null) }
  val listState = rememberLazyListState()

  // Single TextToSpeech instance shut down cleanly on dispose
  val ttsRef = remember { mutableStateOf<TextToSpeech?>(null) }
  DisposableEffect(ctx) {
    var engine: TextToSpeech? = null
    engine = TextToSpeech(ctx.applicationContext) { status ->
      if (status == TextToSpeech.SUCCESS) {
        engine?.language = Locale.getDefault()
      }
    }
    ttsRef.value = engine
    onDispose {
      ttsRef.value?.stop()
      ttsRef.value?.shutdown()
      ttsRef.value = null
    }
  }

  fun sendMessage(rawText: String) {
    val clean = rawText.trim()
    if (clean.isEmpty() || isTyping) return
    input = ""
    lastUserPrompt = clean

    val userMsg = ChatMessage(
      id = UUID.randomUUID().toString(),
      text = clean,
      isUser = true,
    )
    messages.add(userMsg)

    val forgePrompt = ForgeIntent.extract(clean)
    if (forgePrompt != null) {
      val outcome = ForgeController.start(ctx, forgePrompt)
      val replyText = if (outcome is ForgeController.StartOutcome.Started) {
        "Opening the Forge to build your website..."
      } else {
        outcome.spokenMessage
      }
      messages.add(
        ChatMessage(
          id = UUID.randomUUID().toString(),
          text = replyText,
          isUser = false,
          forgePrompt = if (outcome is ForgeController.StartOutcome.Started) forgePrompt else null,
        ),
      )
      appState.recordConversation("Chat", clean, replyText, messages.size)
      if (outcome is ForgeController.StartOutcome.Started) {
        onOpenForge()
      }
      return
    }

    val pendingId = UUID.randomUUID().toString()
    messages.add(
      ChatMessage(
        id = pendingId,
        text = "",
        isUser = false,
        isStreaming = true,
      ),
    )
    isTyping = true

    scope.launch {
      val apiKey = ApiKeyStore.getKey(ctx)
      val systemPrompt = ChatPromptBuilder.build(
        personality = appState.personality,
        language = appState.language,
        assistantName = appState.assistantName,
      )
      val history = messages
        .filter { it.id != pendingId && !it.isError && it.text.isNotBlank() }
        .takeLast(16)
        .map { ChatTurn(isUser = it.isUser, text = it.text) }

      when (val res = GeminiTextClient.reply(apiKey, systemPrompt, history)) {
        is ChatReplyResult.Error -> {
          val idx = messages.indexOfFirst { it.id == pendingId }
          if (idx >= 0) {
            messages[idx] = ChatMessage(
              id = pendingId,
              text = res.message,
              isUser = false,
              isStreaming = false,
              isError = true,
            )
          }
        }
        is ChatReplyResult.Success -> {
          val words = res.text.split(Regex("\\s+")).filter { it.isNotEmpty() }
          if (reducedMotion || words.size <= 1) {
            val idx = messages.indexOfFirst { it.id == pendingId }
            if (idx >= 0) {
              messages[idx] = ChatMessage(
                id = pendingId,
                text = res.text,
                isUser = false,
                isStreaming = false,
              )
            }
          } else {
            val builder = StringBuilder()
            for (wIdx in words.indices) {
              if (wIdx > 0) builder.append(' ')
              builder.append(words[wIdx])
              val idx = messages.indexOfFirst { it.id == pendingId }
              if (idx >= 0) {
                messages[idx] = ChatMessage(
                  id = pendingId,
                  text = builder.toString(),
                  isUser = false,
                  isStreaming = wIdx < words.lastIndex,
                )
              }
              delay(20L)
            }
          }
          appState.recordConversation("Chat", clean, res.text, messages.size)
        }
      }
      isTyping = false
    }
  }

  LaunchedEffect(initialPrompt) {
    if (!initialPrompt.isNullOrBlank() && messages.isEmpty()) {
      sendMessage(initialPrompt)
    }
  }

  LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
    if (messages.isNotEmpty()) {
      listState.animateScrollToItem(messages.lastIndex)
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .imePadding()
      .padding(bottom = bottomInset),
  ) {
    // Header with back, tiny 40 dp live orb, assistant name, status
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = NovaSpacing.lg, vertical = NovaSpacing.md),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onBack,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .clip(CircleShape)
          .background(colors.surfaceGlass)
          .border(1.dp, colors.surfaceBorder, CircleShape)
          .testTag("chat_back_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = "Back",
          tint = colors.textPrimary,
        )
      }
      Spacer(Modifier.width(NovaSpacing.md))
      LiaOrb3D(
        state = if (isTyping) NovaOrbState.THINKING else NovaOrbState.IDLE,
        size = 40.dp,
        amplitude = if (isTyping) 0.35f else 0f,
        style = appState.orbStyle,
        assistantName = appState.assistantName,
      )
      Spacer(Modifier.width(NovaSpacing.md))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = appState.assistantName,
          style = MaterialTheme.typography.titleLarge,
          color = colors.textPrimary,
        )
        Text(
          text = if (isTyping) "Typing..." else "Here to help • ${appState.personality.displayName}",
          style = MaterialTheme.typography.bodySmall,
          color = if (isTyping) colors.accent else colors.textSecondary,
        )
      }
    }

    // Message list
    if (messages.isEmpty()) {
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        contentAlignment = Alignment.Center,
      ) {
        NovaEmptyState(
          title = "Start a conversation",
          subtitle = "Ask anything in Hindi, Hinglish, or English — or say \"ek cafe ki website banao\" to open the Website Forge.",
        )
      }
    } else {
      LazyColumn(
        state = listState,
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = NovaSpacing.lg, vertical = NovaSpacing.md),
        verticalArrangement = Arrangement.spacedBy(NovaSpacing.md),
      ) {
        items(messages, key = { it.id }) { msg ->
          NovaMessageBubble(
            message = msg,
            onCopy = { text ->
              val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
              cm?.setPrimaryClip(ClipData.newPlainText("Lia reply", text))
            },
            onSpeak = { text ->
              ttsRef.value?.speak(text, TextToSpeech.QUEUE_FLUSH, null, msg.id)
            },
            onRetry = {
              lastUserPrompt?.let { sendMessage(it) }
            },
            onOpenForge = if (msg.forgePrompt != null) onOpenForge else null,
          )
        }
      }
    }

    // Floating glass input bar
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = NovaSpacing.lg, vertical = NovaSpacing.md)
        .depthSurface(
          shape = NovaShapes.pill,
          elevation = 10.dp,
          backgroundColor = colors.surfaceGlass,
          borderColor = colors.surfaceBorder,
        )
        .padding(start = NovaSpacing.lg, end = NovaSpacing.xs, top = NovaSpacing.xs, bottom = NovaSpacing.xs),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(modifier = Modifier.weight(1f)) {
        if (input.isEmpty()) {
          Text(
            text = "Message ${appState.assistantName}...",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textTertiary,
          )
        }
        BasicTextField(
          value = input,
          onValueChange = { input = it },
          singleLine = true,
          textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
          cursorBrush = SolidColor(colors.accent),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
          keyboardActions = KeyboardActions(onSend = { sendMessage(input) }),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_input_field"),
        )
      }

      IconButton(
        onClick = { sendMessage(input) },
        enabled = input.isNotBlank() && !isTyping,
        modifier = Modifier
          .size(48.dp)
          .clip(CircleShape)
          .background(if (input.isNotBlank() && !isTyping) colors.accent else colors.surfaceRaised)
          .testTag("chat_send_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.Send,
          contentDescription = "Send message",
          tint = if (input.isNotBlank() && !isTyping) colors.onAccent else colors.textTertiary,
        )
      }
    }
  }
}

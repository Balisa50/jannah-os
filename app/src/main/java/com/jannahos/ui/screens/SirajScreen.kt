package com.jannahos.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.provider.Settings
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jannahos.QiblaActivity
import com.jannahos.QuranCache
import com.jannahos.QuranStore
import com.jannahos.SettingsActivity
import com.jannahos.siraj.actions.ActionExecutionResult
import com.jannahos.siraj.actions.AndroidDeviceActionExecutor
import com.jannahos.siraj.actions.DeviceActionPolicy
import com.jannahos.siraj.actions.SirajDeviceAction
import com.jannahos.siraj.actions.SirajActionPlan
import com.jannahos.siraj.actions.SirajActionPlanner
import com.jannahos.siraj.actions.ActionApproval
import com.jannahos.siraj.actions.SirajActionHistoryStore
import com.jannahos.siraj.memory.SirajMemoryCommandParser
import com.jannahos.siraj.memory.SirajMemoryStore
import com.jannahos.siraj.media.SirajImageTextExtractor
import com.jannahos.siraj.media.SirajImageContentPolicy
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.jannahos.siraj.ai.OpenAiCompatibleProvider
import com.jannahos.siraj.ai.SirajChatMessage
import com.jannahos.siraj.ai.SirajInferenceResult
import com.jannahos.siraj.ai.SirajConversationPolicy
import com.jannahos.siraj.ai.SirajConversationContext
import com.jannahos.siraj.core.SirajAction
import com.jannahos.siraj.knowledge.IslamicReference
import com.jannahos.siraj.knowledge.QuranEvidenceRetriever
import com.jannahos.siraj.knowledge.TafsirEvidenceRetriever
import com.jannahos.siraj.knowledge.EvidencePolicy
import com.jannahos.siraj.knowledge.ClaimCategory
import com.jannahos.siraj.knowledge.EvidenceDecision
import com.jannahos.ui.theme.JannahColors
import com.jannahos.ui.theme.JannahType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext

private data class SirajMessage(
    val text: String,
    val fromUser: Boolean,
    val localOnly: Boolean = false
)

@Composable
fun SirajScreen(onNavigate: (String) -> Unit = {}) {
    val context = LocalContext.current
    var ttsReady by remember { mutableStateOf(false) }
    val textToSpeech = remember(context) {
        TextToSpeech(context.applicationContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
        }
    }
    DisposableEffect(textToSpeech) {
        onDispose {
            textToSpeech.stop()
            textToSpeech.shutdown()
        }
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var aiRequestJob by remember { mutableStateOf<Job?>(null) }
    var isAiRequestRunning by remember { mutableStateOf(false) }
    var activeAiResponseIndex by remember { mutableIntStateOf(-1) }
    var input by remember { mutableStateOf("") }
    var typing by remember { mutableStateOf(false) }
    var replyBySpeech by remember { mutableStateOf(false) }
    // In-app listening (no Android popup) and a hands-free loop: listen, answer aloud, listen again.
    var listening by remember { mutableStateOf(false) }
    var partialSpeech by remember { mutableStateOf("") }
    var handsFree by remember { mutableStateOf(false) }
    val mainHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    var listenAgain by remember { mutableStateOf<() -> Unit>({}) }
    var silentTries by remember { mutableIntStateOf(0) }
    var pendingDeviceAction by remember { mutableStateOf<SirajDeviceAction?>(null) }
    var pendingActionPlan by remember { mutableStateOf<SirajActionPlan?>(null) }
    var pendingActionPrompt by remember { mutableStateOf("") }
    var pendingPermissionAction by remember { mutableStateOf<SirajDeviceAction?>(null) }
    var pendingPermissionReason by remember { mutableStateOf("") }
    var pendingActionQueue by remember { mutableStateOf<List<Pair<SirajDeviceAction, String>>>(emptyList()) }
    var showHistoryClearConfirmation by remember { mutableStateOf(false) }
    var pendingMemoryContent by remember { mutableStateOf<String?>(null) }
    var showMemorySaveConfirmation by remember { mutableStateOf(false) }
    var showMemoryClearConfirmation by remember { mutableStateOf(false) }
    var pendingMemoryDeleteId by remember { mutableStateOf<Long?>(null) }
    var pendingMemoryDeleteContent by remember { mutableStateOf("") }
    var pendingImageText by remember { mutableStateOf<String?>(null) }
    var imageTextConsentGranted by remember { mutableStateOf(false) }
    var showImageTextConsent by remember { mutableStateOf(false) }
    val messages = remember {
        mutableStateListOf(
            SirajMessage(
                "I can help with general questions when an AI provider is connected, navigate Quran and prayer tools, extract text from supported images and PDFs on-device, and take supported device actions after you approve them. Religious answers require verified sources.",
                false
            )
        )
    }

    /** Religious questions: answered only from SIRAJ's bundled, graded sources, shown verbatim. */
    fun runGrounded(question: String, replaceIndex: Int? = null) {
        val index = replaceIndex ?: run { messages.add(SirajMessage("Thinking\u2026", false)); messages.lastIndex }
        if (replaceIndex != null && index in messages.indices) messages[index] = SirajMessage("Looking in SIRAJ's sources\u2026", false)
        isAiRequestRunning = true
        aiRequestJob = scope.launch {
            try {
                val connected = runCatching { com.jannahos.siraj.ai.SirajProviderSettings.load(context) != null }.getOrDefault(false)
                val reply = com.jannahos.siraj.knowledge.GroundedAnswer.answer(context, question, connected)
                if (index in messages.indices) messages[index] = SirajMessage(reply, false)
                if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (index in messages.indices) messages[index] = SirajMessage("Searching SIRAJ's sources failed. Try again.", false)
            } finally {
                isAiRequestRunning = false
                aiRequestJob = null
            }
        }
    }

    fun speakLatestResponse(): Boolean {
        val latest = messages.lastOrNull { !it.fromUser }?.text
            ?.replace("**", "")
            ?.take(4000)
            ?.takeIf { it.isNotBlank() }
            ?: return false
        val hasArabic = latest.any {
            Character.UnicodeScript.of(it.code) == Character.UnicodeScript.ARABIC
        }
        val locale = if (hasArabic) Locale.forLanguageTag("ar") else Locale.getDefault()
        // Prefer a listed offline voice; otherwise the engine's default voice for the language,
        // as long as it also works offline (many phones don't list voices individually).
        val offlineVoice = runCatching {
            textToSpeech.voices.orEmpty().firstOrNull { voice ->
                voice.locale.language == locale.language && !voice.isNetworkConnectionRequired
            } ?: run {
                val ok = textToSpeech.setLanguage(locale)
                textToSpeech.voice?.takeIf {
                    ok >= TextToSpeech.LANG_AVAILABLE && it.locale.language == locale.language && !it.isNetworkConnectionRequired
                }
            }
        }.getOrNull()
        if (offlineVoice == null) {
            val language = locale.getDisplayLanguage(Locale.ENGLISH).ifBlank { "this language" }
            messages.add(
                SirajMessage(
                    "Reading aloud needs a $language voice on this phone. Add one in Settings, Text-to-speech, then try Listen again.",
                    false
                )
            )
            return false
        }
        textToSpeech.voice = offlineVoice
        textToSpeech.speak(
            latest,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "siraj-last-response"
        )
        return true
    }

    fun markLastUserMessageLocalOnly() {
        val index = messages.lastIndex
        if (index >= 0 && messages[index].fromUser) {
            messages[index] = messages[index].copy(localOnly = true)
        }
    }

    fun prepareDeviceAction(action: SirajDeviceAction, prompt: String) {
        val plan = SirajActionPlanner.prepare(
            action = action,
            summary = prompt,
            capabilities = AndroidDeviceActionExecutor.readCapabilities(context),
            nowMillis = System.currentTimeMillis()
        )
        when (plan.state) {
            SirajActionPlan.State.BLOCKED -> {
                pendingPermissionAction = action
                pendingActionPrompt = prompt
                pendingPermissionReason = plan.blockedReason.orEmpty()
            }
            SirajActionPlan.State.AWAITING_CONFIRMATION -> {
                pendingActionPlan = plan
                pendingDeviceAction = action
                pendingActionPrompt = prompt
            }
            else -> Unit
        }
        scope.launch {
            if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
        }
    }

    fun submit(raw: String) {
        val request = raw.trim()
        if (request.isBlank()) return
        messages.add(SirajMessage(request, true))
        input = ""

        val rememberContent = SirajMemoryCommandParser.rememberContent(request)
        if (rememberContent != null) {
            markLastUserMessageLocalOnly()
            pendingMemoryContent = rememberContent
            showMemorySaveConfirmation = true
            return
        }
        if (request.trim().lowercase().startsWith("remember:")) {
            markLastUserMessageLocalOnly()
            messages.add(SirajMessage("Add the text after 'remember:' so I know exactly what to save.", false))
            return
        }
        if (request.trim().lowercase().startsWith("remember ")) {
            markLastUserMessageLocalOnly()
            messages.add(
                SirajMessage(
                    "I won't guess what to save. Use 'remember: ...' or 'remember that ...' to propose a private memory.",
                    false
                )
            )
            return
        }
        if (SirajMemoryCommandParser.isShowMemoryRequest(request)) {
            markLastUserMessageLocalOnly()
            val entries = runCatching { SirajMemoryStore(context).recent(20) }
                .getOrElse { emptyList() }
            val reply = if (entries.isEmpty()) {
                "Your private SIRAJ memory is empty."
            } else {
                "Your private memory (stored encrypted on this device):\n" +
                    entries.joinToString("\n") { "• ${it.content}" }
            }
            messages.add(SirajMessage(reply, false))
            return
        }
        if (SirajMemoryCommandParser.isClearMemoryRequest(request)) {
            markLastUserMessageLocalOnly()
            showMemoryClearConfirmation = true
            return
        }
        val forgetQuery = SirajMemoryCommandParser.forgetQuery(request)
        if (request.trim().lowercase().startsWith("forget:") && forgetQuery == null) {
            markLastUserMessageLocalOnly()
            messages.add(SirajMessage("Add a specific phrase after 'forget:' so I know which memory to find.", false))
            return
        }
        if (forgetQuery != null) {
            markLastUserMessageLocalOnly()
            val matches = runCatching { SirajMemoryStore(context).search(forgetQuery) }
                .getOrElse { emptyList() }
            when (matches.size) {
                0 -> messages.add(SirajMessage("I couldn't find a saved memory matching that phrase.", false))
                1 -> {
                    pendingMemoryDeleteId = matches.first().id
                    pendingMemoryDeleteContent = matches.first().content
                }
                else -> messages.add(
                    SirajMessage(
                        "More than one memory matches. Use a more specific 'forget: ...' phrase so I don't delete the wrong one.",
                        false
                    )
                )
            }
            return
        }

        if (request.lowercase() in setOf("clear action history", "delete action history")) {
            markLastUserMessageLocalOnly()
            showHistoryClearConfirmation = true
            return
        }

        if (request.lowercase() in setOf(
                "action history", "show action history", "recent actions", "show recent actions"
            )
        ) {
            markLastUserMessageLocalOnly()
            val history = runCatching { SirajActionHistoryStore(context).recent(8) }
                .getOrElse { emptyList() }
            val reply = if (history.isEmpty()) {
                "No SIRAJ device actions have been recorded on this device yet."
            } else {
                val formatter = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
                "Recent device actions:\n" + history.joinToString("\n") { entry ->
                    "${formatter.format(Date(entry.createdAt))} · ${entry.summary} — ${entry.status}"
                }
            }
            messages.add(SirajMessage(reply, false))
            scope.launch {
                if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
            }
            return
        }

        val actionSegments = request.split(Regex("\\s+then\\s+", RegexOption.IGNORE_CASE))
        if (actionSegments.size > 1 && actionSegments.any { parseDeviceAction(it) != null }) {
            markLastUserMessageLocalOnly()
            val sequence = parseDeviceActionSequence(request)
            if (sequence == null) {
                pendingActionQueue = emptyList()
                messages.add(
                    SirajMessage(
                        "I couldn't safely parse every step in that action sequence. No device action was taken. Separate supported actions with the word 'then'.",
                        false
                    )
                )
                return
            }
            pendingActionQueue = sequence.drop(1)
            val first = sequence.first()
            prepareDeviceAction(first.first, first.second)
            return
        }

        val requestedDeviceAction = parseDeviceAction(request)
        if (requestedDeviceAction != null) {
            markLastUserMessageLocalOnly()
            pendingActionQueue = emptyList()
            prepareDeviceAction(requestedDeviceAction.first, requestedDeviceAction.second)
            return
        }

        val route = com.jannahos.siraj.core.SirajOrchestrator.route(
            request,
            QuranCache.SURAHS
        )
        when (route) {
            is com.jannahos.siraj.core.SirajRoute.AppAction ->
                messages.add(SirajMessage(route.userMessage, false))

            is com.jannahos.siraj.core.SirajRoute.LocalReply ->
                messages.add(SirajMessage(route.message, false))

            is com.jannahos.siraj.core.SirajRoute.IslamicKnowledgeUnavailable -> {
                pendingImageText = null
                imageTextConsentGranted = false
                runGrounded(request)
            }

            is com.jannahos.siraj.core.SirajRoute.GeneralConversation -> {
                val imageText = pendingImageText.takeIf { imageTextConsentGranted }
                if (
                    imageText != null &&
                    (SirajImageContentPolicy.requiresIslamicReview(imageText) ||
                        SirajConversationPolicy.isReligiousRequest("${route.prompt} ${imageText}"))
                ) {
                    messages.add(
                        SirajMessage(
                            "This image text contains Arabic or Islamic references. I won't send it to a general-purpose AI. SIRAJ's verified Islamic research workflow is not ready yet.",
                            false,
                            localOnly = true
                        )
                    )
                    pendingImageText = null
                    imageTextConsentGranted = false
                    return
                }
                val providerPrompt = if (imageText != null) {
                    "${route.prompt}\n\nText extracted on-device from your selected image (OCR; not independently verified):\n$imageText"
                } else route.prompt
                if (imageText != null) {
                    pendingImageText = null
                    imageTextConsentGranted = false
                }
                if (isAiRequestRunning) {
                    messages.add(
                        SirajMessage(
                            "An AI request is already running. Cancel it before sending another AI question.",
                            false
                        )
                    )
                    return
                }
                if (imageText == null && SirajConversationPolicy.isReligiousRequest(route.prompt)) {
                    runGrounded(route.prompt)
                    return
                }
                messages.add(SirajMessage("Thinking…", false))
                val responseIndex = messages.lastIndex
                activeAiResponseIndex = responseIndex
                isAiRequestRunning = true
                aiRequestJob = scope.launch {
                    try {
                        val conversation = messages
                            .filterNot { it.text == "Thinking…" || it.localOnly }
                            .dropLast(1)
                            .map { message ->
                                SirajChatMessage(
                                    role = if (message.fromUser) "user" else "assistant",
                                    content = message.text
                                )
                            }
                        val response = OpenAiCompatibleProvider(context).complete(
                            listOf(
                                SirajChatMessage(
                                    role = "system",
                                    content = SirajConversationPolicy.GENERAL_ASSISTANT_SYSTEM_PROMPT
                                )
                            ) + SirajConversationContext.build(conversation, providerPrompt)
                        )
                        // A general answer that turns religious is redone from SIRAJ's sources
                        // rather than shown unsourced.
                        // (A short pleasantry like "alhamdulillah, I'm well" is left alone.)
                        if (response is SirajInferenceResult.Success && (response.text.contains(SirajConversationPolicy.SOURCES_NEEDED) ||
                                (response.text.length > 200 && SirajConversationPolicy.isReligiousRequest(response.text)))) {
                            isAiRequestRunning = false
                            aiRequestJob = null
                            activeAiResponseIndex = -1
                            runGrounded(route.prompt, replaceIndex = responseIndex)
                            return@launch
                        }
                        val reply = when (response) {
                            is SirajInferenceResult.Success -> response.text
                            is SirajInferenceResult.Failure -> response.message
                        }
                        if (responseIndex in messages.indices) {
                            messages[responseIndex] = SirajMessage(reply, false)
                        }
                        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        if (responseIndex in messages.indices) {
                            messages[responseIndex] = SirajMessage(
                                "The AI request failed unexpectedly. Check the provider settings and try again.",
                                false
                            )
                        }
                    } finally {
                        isAiRequestRunning = false
                        aiRequestJob = null
                        activeAiResponseIndex = -1
                    }
                }
            }
        }

        when (val action = (route as? com.jannahos.siraj.core.SirajRoute.AppAction)?.action) {
            is SirajAction.ShowAyah -> {
                scope.launch {
                    val evidence = QuranEvidenceRetriever.getAyah(
                        context,
                        action.surah,
                        action.ayah
                    )
                    val tafsir = if (evidence != null) {
                        TafsirEvidenceRetriever.getAyah(action.surah, action.ayah)
                    } else {
                        null
                    }
                    val reference = evidence?.reference as? IslamicReference.Quran
                    val tafsirReview = if (evidence != null && tafsir != null) {
                        EvidencePolicy.review(
                            ClaimCategory.QURAN_EXPLANATION,
                            listOf(evidence, tafsir)
                        )
                    } else {
                        null
                    }
                    val tafsirSection = when {
                        tafsir == null ->
                            "Tafsir retrieval is unavailable right now. I am showing the exact Arabic ayah only, without guessing its meaning."
                        tafsirReview?.decision == EvidenceDecision.ACCEPTED ->
                            "Tafsir Ibn Kathir (English text; source identifies Hafiz Ibn Kathir):\n${tafsir.text}\n\nSource: Quran.com Tafsir resource 169. The current integration does not identify the English translator or edition. This is one tafsir source, not a fatwa or a statement of scholarly consensus."
                        else ->
                            "The tafsir excerpt did not pass SIRAJ's source checks, so I have not displayed it as an explanation."
                    }
                    val response = if (evidence != null && reference != null) {
                        "${evidence.text}\n\nSurah ${action.surahName} · Ayah ${reference.ayah}\nArabic text from the bundled Quran asset; its edition/provenance is not yet recorded.\n\n${tafsirSection}"
                    } else {
                        "I couldn't verify that ayah in the bundled Quran text. Check the Surah and ayah number; I haven't substituted a nearby verse."
                    }
                    messages.add(SirajMessage(response, false))
                    if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
                }
            }
            is SirajAction.OpenSurah ->
                onNavigate("mushaf/${QuranStore.firstPageOfSurah(action.number)}/604")
            SirajAction.OpenQuran -> onNavigate("quran")
            SirajAction.OpenPrayerTimes -> onNavigate("pray")
            SirajAction.OpenQibla ->
                context.startActivity(Intent(context, QiblaActivity::class.java))
            SirajAction.OpenQuranSearch -> onNavigate("search")
            SirajAction.OpenAdhkar -> onNavigate("adhkar")
            SirajAction.OpenNotes -> onNavigate("notes")
            SirajAction.OpenSettings ->
                context.startActivity(Intent(context, SettingsActivity::class.java))
            null -> Unit
        }

        scope.launch {
            if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingPermissionAction
        if (granted && action != null) {
            val freshCapabilities = AndroidDeviceActionExecutor.readCapabilities(context)
            val decision = DeviceActionPolicy.evaluate(
                action = action,
                capabilities = freshCapabilities,
                userConfirmed = false,
                nowMillis = System.currentTimeMillis()
            )
            if (decision == com.jannahos.siraj.actions.ActionDecision.NeedsConfirmation) {
                pendingDeviceAction = action
                pendingActionPlan = SirajActionPlanner.prepare(
                    action, pendingActionPrompt.ifBlank { "Confirm this action?" },
                    freshCapabilities, System.currentTimeMillis()
                )
                pendingPermissionAction = null
                pendingPermissionReason = ""
            } else if (decision is com.jannahos.siraj.actions.ActionDecision.Blocked) {
                pendingPermissionReason = decision.reason
            }
        } else if (!granted) {
            pendingPermissionReason = "Notification permission was not granted. No action was taken."
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingImageText = null
            imageTextConsentGranted = false
            messages.add(SirajMessage("Reading PDF pages on this device…", false, localOnly = true))
            scope.launch {
                val extracted = try {
                    Result.success(SirajImageTextExtractor.extractPdfText(context, uri))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Result.failure(error)
                }
                if (extracted.isFailure) {
                    messages.add(
                        SirajMessage(
                            "I couldn't read that PDF: ${extracted.exceptionOrNull()?.message ?: "unknown error"}",
                            false,
                            localOnly = true
                        )
                    )
                } else {
                    val text = extracted.getOrDefault("").trim()
                    if (text.isBlank()) {
                        messages.add(
                            SirajMessage(
                                "I couldn't find readable Latin-script text in that PDF. Arabic-script OCR is not supported yet.",
                                false,
                                localOnly = true
                            )
                        )
                    } else {
                        pendingImageText = text
                        val restricted = SirajImageContentPolicy.requiresIslamicReview(text)
                        messages.add(
                            SirajMessage(
                                "Text extracted on-device from the PDF (the document was not uploaded):\n${text.take(1400)}${if (text.length > 1400) "…" else ""}",
                                false,
                                localOnly = true
                            )
                        )
                        if (restricted) {
                            messages.add(
                                SirajMessage(
                                    "This text contains Arabic or Islamic references. I can show the extracted text, but I won't send it to a general AI provider.",
                                    false,
                                    localOnly = true
                                )
                            )
                        } else {
                            showImageTextConsent = true
                        }
                    }
                }
                if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
            }
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingImageText = null
            imageTextConsentGranted = false
            messages.add(SirajMessage("Reading image on this device…", false, localOnly = true))
            scope.launch {
                val extracted = try {
                    Result.success(SirajImageTextExtractor.extractText(context, uri))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Result.failure(error)
                }
                if (extracted.isFailure) {
                    messages.add(
                        SirajMessage(
                            "I couldn't read that image: ${extracted.exceptionOrNull()?.message ?: "unknown error"}",
                            false,
                            localOnly = true
                        )
                    )
                } else {
                    val text = extracted.getOrDefault("").trim()
                    if (text.isBlank()) {
                        messages.add(
                            SirajMessage("I couldn't find readable Latin-script text. Arabic-script OCR is not supported yet.", false, localOnly = true)
                        )
                    } else {
                        pendingImageText = text
                        val restricted = SirajImageContentPolicy.requiresIslamicReview(text)
                        messages.add(
                            SirajMessage(
                                "Latin-script text extracted on-device (the image was not uploaded):\n${text.take(1400)}${if (text.length > 1400) "…" else ""}",
                                false,
                                localOnly = true
                            )
                        )
                        if (restricted) {
                            messages.add(
                                SirajMessage(
                                    "This text contains Arabic or Islamic references. I can show the extracted text, but I won't send it to a general AI provider.",
                                    false,
                                    localOnly = true
                                )
                            )
                        } else {
                            showImageTextConsent = true
                        }
                    }
                }
                if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
            }
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val spokenRequest = if (result.resultCode == Activity.RESULT_OK) {
            result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
        } else null

        if (!spokenRequest.isNullOrBlank()) {
            submit(spokenRequest)
        }
    }

    var pendingDisclosure by remember { mutableStateOf<SpecialAccess?>(null) }

    fun openPermissionSettings(action: SirajDeviceAction) {
        val capabilities = AndroidDeviceActionExecutor.readCapabilities(context)
        val currentDecision = DeviceActionPolicy.evaluate(
            action = action,
            capabilities = capabilities,
            userConfirmed = false,
            nowMillis = System.currentTimeMillis()
        )
        if (currentDecision == com.jannahos.siraj.actions.ActionDecision.NeedsConfirmation) {
            pendingDeviceAction = action
            pendingActionPlan = SirajActionPlanner.prepare(
                action, pendingActionPrompt.ifBlank { "Confirm this action?" },
                capabilities, System.currentTimeMillis()
            )
            pendingPermissionAction = null
            pendingPermissionReason = ""
            return
        }
        if (currentDecision is com.jannahos.siraj.actions.ActionDecision.Blocked) {
            pendingPermissionReason = currentDecision.reason
        }
        val needsNotificationPermission =
            !capabilities.notificationsAllowed &&
                action is SirajDeviceAction.ScheduleReminder

        if (needsNotificationPermission) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }

        // Accessibility and notification access need Google Play's prominent
        // disclosure and explicit consent before the settings page opens.
        val special = when {
            (action is SirajDeviceAction.SetSalahShield || action is SirajDeviceAction.StartPrayNow) &&
                !capabilities.notificationListenerEnabled -> SpecialAccess.NOTIFICATIONS
            else -> null
        }
        if (special != null) {
            pendingDisclosure = special
            return
        }

        val settingsIntent = when {
            action is SirajDeviceAction.SetDoNotDisturb &&
                !capabilities.notificationPolicyAccess ->
                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)

            (action is SirajDeviceAction.SetSalahShield || action is SirajDeviceAction.StartPrayNow) &&
                !capabilities.notificationListenerEnabled ->
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

            action is SirajDeviceAction.ScheduleReminder &&
                !capabilities.exactAlarmsAllowed ->
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    data = Uri.parse("package:${context.packageName}")
                }

            else -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        }

        runCatching { context.startActivity(settingsIntent) }
            .onFailure {
                messages.add(SirajMessage("Android settings could not be opened. Open this app's settings manually and grant the required access.", false))
            }
    }

    val recognizer = remember(context) {
        if (android.speech.SpeechRecognizer.isRecognitionAvailable(context))
            android.speech.SpeechRecognizer.createSpeechRecognizer(context) else null
    }
    DisposableEffect(recognizer) { onDispose { recognizer?.destroy() } }

    fun listenNow() {
        val r = recognizer ?: return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        partialSpeech = ""
        listening = true
        runCatching { r.startListening(intent) }.onFailure { listening = false }
    }

    LaunchedEffect(recognizer) {
        listenAgain = { listenNow() }
        recognizer?.setRecognitionListener(object : android.speech.RecognitionListener {
            override fun onReadyForSpeech(params: android.os.Bundle?) { listening = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: android.os.Bundle?) {}
            override fun onPartialResults(partialResults: android.os.Bundle?) {
                partialResults?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()?.let { partialSpeech = it }
            }
            override fun onResults(results: android.os.Bundle?) {
                listening = false
                silentTries = 0
                val heard = results?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                partialSpeech = ""
                if (!heard.isNullOrBlank()) { replyBySpeech = true; submit(heard) } else handsFree = false
            }
            override fun onError(error: Int) {
                listening = false
                partialSpeech = ""
                // A moment of silence just listens again; a few in a row end the conversation.
                val silence = error == android.speech.SpeechRecognizer.ERROR_NO_MATCH ||
                    error == android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                if (silence && handsFree && silentTries < 3) {
                    silentTries++
                    mainHandler.postDelayed({ if (handsFree && !listening) listenAgain() }, 300)
                    return
                }
                silentTries = 0
                handsFree = false
                if (error == android.speech.SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    messages.add(SirajMessage("SIRAJ needs microphone access to listen. Allow it in the app's permissions.", false))
                }
            }
        })
        // When an answer has been read aloud, listen for the next question.
        textToSpeech.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) { mainHandler.post { if (handsFree && !listening) listenAgain() } }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {}
        })
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) listenNow() else {
            handsFree = false
            messages.add(SirajMessage("Microphone access was declined, so SIRAJ can't listen. You can still type.", false))
        }
    }

    fun stopVoice() {
        handsFree = false
        listening = false
        partialSpeech = ""
        runCatching { recognizer?.cancel() }
        if (textToSpeech.isSpeaking) textToSpeech.stop()
    }

    // Opening SIRAJ starts the conversation: it listens straight away, no tap needed.
    LaunchedEffect(recognizer) {
        if (recognizer != null && !handsFree) {
            silentTries = 0
            handsFree = true
            replyBySpeech = true
            val granted = androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
            if (granted) listenNow() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun startVoiceInput() {
        silentTries = 0
        if (recognizer != null) {
            val granted = androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
            if (granted) listenNow() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak a request for SIRAJ")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        runCatching { speechLauncher.launch(speechIntent) }
            .onFailure {
                messages.add(
                    SirajMessage(
                        "Voice input isn't available through the speech service on this device. You can still type a request.",
                        false
                    )
                )
            }
    }

    pendingDisclosure?.let { access ->
        AccessDisclosureDialog(
            access = access,
            onAgree = {
                pendingDisclosure = null
                access.open(context)
            },
            onDismiss = { pendingDisclosure = null }
        )
    }

    // Opened by holding the power/home button (SIRAJ as digital assistant).
    val voiceRequest = com.jannahos.siraj.layer.VoiceLaunch.pending
    LaunchedEffect(voiceRequest) {
        if (com.jannahos.siraj.layer.VoiceLaunch.consume()) { replyBySpeech = true; startVoiceInput() }
    }

    if (showImageTextConsent && pendingImageText != null) {
        AlertDialog(
            onDismissRequest = {
                showImageTextConsent = false
                pendingImageText = null
                imageTextConsentGranted = false
            },
            title = { Text("Use extracted text with AI?") },
            text = {
                Text(
                    "This recognizer reads Latin-script text; Arabic-script OCR is not supported yet. Only extracted text will be sent to your configured AI provider when you ask a question. The original image stays on this device. Continue only if the text is safe to share.",
                    color = JannahColors.Body
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    imageTextConsentGranted = true
                    showImageTextConsent = false
                    messages.add(
                        SirajMessage(
                            "Consent granted. Ask your question; only the extracted text will be sent, not the image.",
                            false,
                            localOnly = true
                        )
                    )
                }) { Text("Allow extracted text", color = JannahColors.OrangeDeep) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showImageTextConsent = false
                    pendingImageText = null
                    imageTextConsentGranted = false
                    messages.add(
                        SirajMessage("Image text discarded. Nothing was sent to an AI provider.", false, localOnly = true)
                    )
                }) { Text("Discard", color = JannahColors.Muted) }
            },
            containerColor = JannahColors.Surface
        )
    }

    if (showMemorySaveConfirmation && pendingMemoryContent != null) {
        AlertDialog(
            onDismissRequest = {
                showMemorySaveConfirmation = false
                pendingMemoryContent = null
            },
            title = { Text("Save private memory?", fontFamily = com.jannahos.ui.theme.Barlow, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "${pendingMemoryContent}\n\nThis will be stored encrypted on this device only. It will not be added to AI provider prompts or the current partial backup.",
                    color = JannahColors.Body
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val saved = runCatching {
                        SirajMemoryStore(context).add(pendingMemoryContent.orEmpty())
                    }.getOrDefault(false)
                    messages.add(
                        SirajMessage(
                            if (saved) "Saved to your encrypted private memory on this device."
                            else "I couldn't save that memory. It may already exist or local storage may be unavailable.",
                            false
                        )
                    )
                    showMemorySaveConfirmation = false
                    pendingMemoryContent = null
                }) { Text("Save memory", color = JannahColors.OrangeDeep) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showMemorySaveConfirmation = false
                    pendingMemoryContent = null
                }) { Text("Cancel", color = JannahColors.Muted) }
            },
            containerColor = JannahColors.Surface
        )
    }

    if (showMemoryClearConfirmation) {
        AlertDialog(
            onDismissRequest = { showMemoryClearConfirmation = false },
            title = { Text("Clear private memory?", fontFamily = com.jannahos.ui.theme.Barlow, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "This permanently deletes your encrypted SIRAJ memory entries from this device. It does not change device settings, reminders or action history.",
                    color = JannahColors.Body
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val cleared = runCatching { SirajMemoryStore(context).clear() }.isSuccess
                    messages.add(
                        SirajMessage(
                            if (cleared) "Private memory cleared."
                            else "I couldn't clear private memory. No device settings were changed.",
                            false
                        )
                    )
                    showMemoryClearConfirmation = false
                }) { Text("Clear memory", color = JannahColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { showMemoryClearConfirmation = false }) {
                    Text("Cancel", color = JannahColors.Muted)
                }
            },
            containerColor = JannahColors.Surface
        )
    }

    val memoryIdToDelete = pendingMemoryDeleteId
    if (memoryIdToDelete != null) {
        AlertDialog(
            onDismissRequest = {
                pendingMemoryDeleteId = null
                pendingMemoryDeleteContent = ""
            },
            title = { Text("Forget this memory?", fontFamily = com.jannahos.ui.theme.Barlow, fontWeight = FontWeight.Bold) },
            text = { Text(pendingMemoryDeleteContent, color = JannahColors.Body) },
            confirmButton = {
                TextButton(onClick = {
                    val deleted = runCatching {
                        SirajMemoryStore(context).delete(memoryIdToDelete)
                    }.getOrDefault(false)
                    messages.add(
                        SirajMessage(
                            if (deleted) "That private memory was deleted."
                            else "I couldn't delete that memory.",
                            false
                        )
                    )
                    pendingMemoryDeleteId = null
                    pendingMemoryDeleteContent = ""
                }) { Text("Forget", color = JannahColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingMemoryDeleteId = null
                    pendingMemoryDeleteContent = ""
                }) { Text("Cancel", color = JannahColors.Muted) }
            },
            containerColor = JannahColors.Surface
        )
    }

    if (showHistoryClearConfirmation) {
        AlertDialog(
            onDismissRequest = { showHistoryClearConfirmation = false },
            title = {
                Text(
                    "Clear action history?",
                    fontFamily = com.jannahos.ui.theme.Barlow,
                    fontWeight = FontWeight.Bold,
                    color = JannahColors.Ink
                )
            },
            text = {
                Text(
                    "This permanently clears the encrypted on-device record of SIRAJ actions. It does not change device settings or cancel reminders.",
                    color = JannahColors.Body
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cleared = runCatching {
                            SirajActionHistoryStore(context).clear()
                        }.isSuccess
                        messages.add(
                            SirajMessage(
                                if (cleared) "Action history cleared. Device settings and reminders were not changed."
                                else "I couldn't clear the action history. No device settings were changed.",
                                false
                            )
                        )
                        showHistoryClearConfirmation = false
                    }
                ) { Text("Clear history", color = JannahColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { showHistoryClearConfirmation = false }) {
                    Text("Cancel", color = JannahColors.Muted)
                }
            },
            containerColor = JannahColors.Surface
        )
    }

    val actionToConfirm = pendingDeviceAction
    if (actionToConfirm != null) {
        AlertDialog(
            onDismissRequest = {
                pendingDeviceAction = null
                pendingActionPlan = null
                pendingActionPrompt = ""
                pendingActionQueue = emptyList()
            },
            title = {
                Text(
                    "Confirm action",
                    fontFamily = com.jannahos.ui.theme.Barlow,
                    fontWeight = FontWeight.Bold,
                    color = JannahColors.Ink
                )
            },
            text = {
                Text(
                    "$pendingActionPrompt\n\nSIRAJ will only perform this action after your confirmation.",
                    color = JannahColors.Body
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val plan = pendingActionPlan
                        val approval = plan?.let {
                            SirajActionPlanner.approve(
                                plan = it,
                                confirmed = true,
                                freshCapabilities = AndroidDeviceActionExecutor.readCapabilities(context),
                                nowMillis = System.currentTimeMillis()
                            )
                        }
                        val result = when (approval) {
                            is ActionApproval.Approved -> AndroidDeviceActionExecutor.execute(
                                context = context,
                                action = actionToConfirm,
                                userConfirmed = true
                            ).also { execution ->
                                pendingActionPlan = SirajActionPlanner.finish(approval.plan, execution)
                            }
                            is ActionApproval.Blocked -> {
                                pendingActionPlan = approval.plan
                                ActionExecutionResult.Blocked(approval.reason)
                            }
                            is ActionApproval.Cancelled, null ->
                                ActionExecutionResult.Blocked("This action was not approved.")
                        }
                        runCatching {
                            SirajActionHistoryStore(context).record(
                                actionToConfirm, pendingActionPrompt, result
                            )
                        }
                        val response = when (result) {
                            ActionExecutionResult.Completed -> "Done. Android accepted the action."
                            ActionExecutionResult.NeedsConfirmation -> "This action still needs confirmation."
                            is ActionExecutionResult.Blocked -> result.reason
                            is ActionExecutionResult.Failed -> "Android could not complete it: ${result.reason}"
                        }
                        messages.add(SirajMessage(response, false))

                        val nextStep = if (result == ActionExecutionResult.Completed) {
                            pendingActionQueue.firstOrNull()
                        } else null
                        if (nextStep != null) {
                            pendingActionQueue = pendingActionQueue.drop(1)
                            pendingDeviceAction = null
                            pendingActionPlan = null
                            pendingActionPrompt = nextStep.second
                            val nextPlan = SirajActionPlanner.prepare(
                                action = nextStep.first,
                                summary = nextStep.second,
                                capabilities = AndroidDeviceActionExecutor.readCapabilities(context),
                                nowMillis = System.currentTimeMillis()
                            )
                            when (nextPlan.state) {
                                SirajActionPlan.State.AWAITING_CONFIRMATION -> {
                                    pendingDeviceAction = nextStep.first
                                    pendingActionPlan = nextPlan
                                    pendingPermissionAction = null
                                    pendingPermissionReason = ""
                                }
                                SirajActionPlan.State.BLOCKED -> {
                                    pendingPermissionAction = nextStep.first
                                    pendingPermissionReason = nextPlan.blockedReason.orEmpty()
                                }
                                else -> {
                                    pendingActionQueue = emptyList()
                                    pendingActionPrompt = ""
                                }
                            }
                        } else {
                            pendingActionQueue = emptyList()
                            pendingDeviceAction = null
                            pendingActionPlan = null
                            pendingActionPrompt = ""
                        }
                        scope.launch {
                            if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
                        }
                    }
                ) {
                    Text("Confirm", color = JannahColors.OrangeDeep)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        runCatching {
                            SirajActionHistoryStore(context).recordCancelled(
                                actionToConfirm, pendingActionPrompt
                            )
                        }
                        messages.add(SirajMessage("No action was taken. Remaining steps were cancelled.", false))
                        pendingDeviceAction = null
                        pendingActionPlan = null
                        pendingActionPrompt = ""
                        pendingActionQueue = emptyList()
                    }
                ) {
                    Text("Cancel", color = JannahColors.Muted)
                }
            },
            containerColor = JannahColors.Surface
        )
    }

    val actionNeedingPermission = pendingPermissionAction
    if (actionNeedingPermission != null) {
        AlertDialog(
            onDismissRequest = {
                pendingPermissionAction = null
                pendingPermissionReason = ""
                pendingActionPrompt = ""
                pendingActionQueue = emptyList()
            },
            title = { Text("Permission needed", fontFamily = com.jannahos.ui.theme.Barlow, fontWeight = FontWeight.Bold) },
            text = { Text(pendingPermissionReason, color = JannahColors.Body) },
            confirmButton = {
                TextButton(onClick = { openPermissionSettings(actionNeedingPermission) }) {
                    Text("Open settings", color = JannahColors.OrangeDeep)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingPermissionAction = null
                    pendingPermissionReason = ""
                    pendingActionPrompt = ""
                    pendingActionQueue = emptyList()
                }) {
                    Text("Not now", color = JannahColors.Muted)
                }
            },
            containerColor = JannahColors.Surface
        )
    }

    val onlyIntro = messages.size <= 1
    val hasReplies = messages.drop(1).any { !it.fromUser }

    // Voice-first: a request that was spoken gets its answer spoken back,
    // as long as an offline voice exists (SIRAJ never switches to a network voice).
    val lastReply = messages.lastOrNull()?.takeIf { !it.fromUser }?.text
    LaunchedEffect(lastReply, replyBySpeech) {
        if (replyBySpeech && lastReply != null && lastReply != "Thinking…" && ttsReady) {
            replyBySpeech = false
            val spoke = speakLatestResponse()
            if (!spoke && handsFree) listenNow()
        }
    }

    val tone = remember {
        runCatching {
            val times = com.jannahos.SalahScheduler.todayTimes(
                context, com.jannahos.Settings.lat(context), com.jannahos.Settings.lon(context)
            )
            com.jannahos.ui.theme.PrayerTone.of(currentPrayerKey(times, com.jannahos.SirajClock.now()))
        }.getOrDefault(com.jannahos.ui.theme.PrayerTone.Isha)
    }
    val showComposer = typing || input.isNotEmpty()
    val focusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(typing) { if (typing) runCatching { focusRequester.requestFocus() } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(JannahColors.Cream)
    ) {
        // A soft glow of the current prayer's colour at the top of the screen.
        Box(
            Modifier.fillMaxWidth().height(360.dp).background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(tone.mid.copy(alpha = 0.55f), tone.base.copy(alpha = 0.25f), JannahColors.Cream)
                )
            )
        )

        Column(Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 20.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("SIRAJ", style = JannahType.eyebrow.copy(fontSize = 14.sp, letterSpacing = 5.sp), color = JannahColors.Ink)
                    Text(
                        if (isAiRequestRunning) "Thinking…" else "Speak. It answers with sources.",
                        style = JannahType.caption,
                        color = if (isAiRequestRunning) tone.accent else JannahColors.Muted
                    )
                }
                if (ttsReady && hasReplies) {
                    Text(
                        if (textToSpeech.isSpeaking) "Stop" else "Listen",
                        style = JannahType.caption.copy(fontWeight = FontWeight.SemiBold),
                        color = JannahColors.Ink,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .border(1.dp, JannahColors.Ink.copy(alpha = 0.3f), RoundedCornerShape(50))
                            .clickable {
                                if (textToSpeech.isSpeaking) textToSpeech.stop() else speakLatestResponse()
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            if (onlyIntro) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().padding(horizontal = 28.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.height(36.dp))
                    MicOrb(tone = tone, size = 156.dp, onClick = { if (handsFree || listening) stopVoice() else { handsFree = true; replyBySpeech = true; startVoiceInput() } })
                    Spacer(Modifier.height(22.dp))
                    Text(
                        when { listening && partialSpeech.isNotBlank() -> partialSpeech; listening -> "Listening\u2026"; else -> "Tap and talk" },
                        style = JannahType.title, color = JannahColors.Ink, textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Or hold the home button from any app.",
                        style = JannahType.bodySmall, color = JannahColors.Muted
                    )
                    Spacer(Modifier.height(34.dp))
                    Column(Modifier.fillMaxWidth()) {
                        Text("SAY", style = JannahType.eyebrow, color = JannahColors.OrangeDeep)
                        Spacer(Modifier.height(4.dp))
                        PromptRow("“I'm going to pray”", "Notifications wait for 25 minutes") { submit("I'm going to pray") }
                        PromptRow("“Remind me after Isha to call my mother”", "Reminders tied to prayer, not the clock") { typing = true; input = "remind me after isha to " }
                        PromptRow("“Open Al-Kahf” or “2:255”", "Any surah, any ayah") { submit("Open Surah Al-Kahf") }
                        PromptRow("“Find Qibla”", "Direction to the Kaaba") { submit("Find Qibla") }
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Suggestion("Read text from an image") {
                                imagePickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            Suggestion("Read a PDF") { documentPickerLauncher.launch(arrayOf("application/pdf")) }
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    itemsIndexed(messages) { index, message ->
                        if (index == 0) return@itemsIndexed
                        if (message.fromUser) {
                            Text(
                                message.text,
                                style = JannahType.title.copy(fontSize = 22.sp, lineHeight = 28.sp),
                                color = JannahColors.Ink,
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                            )
                        } else {
                            Row(Modifier.fillMaxWidth()) {
                                Box(
                                    Modifier
                                        .padding(top = 4.dp, end = 14.dp)
                                        .width(2.dp)
                                        .height(18.dp)
                                        .background(tone.accent)
                                )
                                Text(
                                    com.jannahos.ui.kit.MarkdownLite.render(message.text),
                                    style = JannahType.body,
                                    color = JannahColors.Body,
                                    lineHeight = 25.sp
                                )
                            }
                        }
                    }
                }
            }

            // Composer: typing is the fallback, the mic is the default.
            if (showComposer) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(JannahColors.Surface)
                        .border(1.dp, JannahColors.Border, RoundedCornerShape(28.dp))
                        .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.weight(1f).padding(vertical = 10.dp)) {
                        if (input.isEmpty()) {
                            Text("Type to SIRAJ", style = JannahType.body, color = JannahColors.Faint)
                        }
                        androidx.compose.foundation.text.BasicTextField(
                            value = input,
                            onValueChange = { input = it },
                            maxLines = 4,
                            textStyle = JannahType.body.copy(color = JannahColors.Ink),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(JannahColors.Orange),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { replyBySpeech = false; submit(input) }),
                            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
                        )
                    }
                    val canSend = input.isNotBlank()
                    Box(
                        Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (canSend) JannahColors.Ink else JannahColors.SurfaceAlt)
                            .clickable {
                                if (canSend) { replyBySpeech = false; submit(input) } else typing = false
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (canSend) {
                            androidx.compose.material3.Icon(
                                androidx.compose.ui.res.painterResource(com.jannahos.R.drawable.ic_send),
                                contentDescription = "Send",
                                tint = JannahColors.Cream,
                                modifier = Modifier.size(22.dp)
                            )
                        } else {
                            Text("✕", color = JannahColors.Muted, fontSize = 16.sp,
                                modifier = Modifier.semantics { contentDescription = "Close keyboard" })
                        }
                    }
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.weight(1f)) {
                        Text(
                            when {
                                listening && partialSpeech.isNotBlank() -> partialSpeech
                                listening -> "Listening\u2026"
                                handsFree -> "Tap mic to stop"
                                else -> "Type"
                            },
                            maxLines = 2,
                            style = JannahType.button,
                            color = if (listening) JannahColors.Orange else JannahColors.Muted,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { typing = true }
                                .padding(horizontal = 4.dp, vertical = 12.dp)
                        )
                    }
                    if (!onlyIntro) {
                        MicOrb(tone = tone, size = 72.dp, onClick = { if (handsFree || listening) stopVoice() else { handsFree = true; replyBySpeech = true; startVoiceInput() } })
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                        if (isAiRequestRunning) {
                            Text(
                                "Cancel",
                                style = JannahType.button,
                                color = JannahColors.Ink,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        val index = activeAiResponseIndex
                                        if (index in messages.indices && messages[index].text == "Thinking…") {
                                            messages[index] = SirajMessage("Request cancelled.", false)
                                        }
                                        aiRequestJob?.cancel()
                                    }
                                    .padding(horizontal = 4.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The mic: a solid light disc with soft rings in the colour of the current prayer. */
@Composable
private fun MicOrb(tone: com.jannahos.ui.theme.PrayerTone, size: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    val pulse = androidx.compose.animation.core.rememberInfiniteTransition(label = "orb")
    val ring by pulse.animateFloat(
        initialValue = 0.86f, targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(1800),
            androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "ring"
    )
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(size * ring).clip(RoundedCornerShape(50))
                .background(tone.glow.copy(alpha = 0.18f))
        )
        Box(
            Modifier.size(size * 0.78f).clip(RoundedCornerShape(50))
                .background(tone.glow.copy(alpha = 0.28f))
        )
        Box(
            Modifier.size(size * 0.58f).clip(RoundedCornerShape(50))
                .background(JannahColors.Ink)
                .clickable(onClick = onClick)
                .semantics { contentDescription = "Speak to SIRAJ" },
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.material3.Icon(
                androidx.compose.ui.res.painterResource(com.jannahos.R.drawable.ic_mic),
                contentDescription = null,
                tint = tone.base,
                modifier = Modifier.size(size * 0.22f)
            )
        }
    }
}

@Composable
private fun PromptRow(title: String, detail: String, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp)
    ) {
        Text(title, style = JannahType.body.copy(fontWeight = FontWeight.Medium), color = JannahColors.Ink)
        Text(detail, style = JannahType.caption, color = JannahColors.Muted)
    }
}

@Composable
private fun Suggestion(label: String, onClick: () -> Unit) {
    Text(
        label,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, JannahColors.Border, RoundedCornerShape(50))
            .background(JannahColors.Surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        style = JannahType.caption,
        color = JannahColors.Ink
    )
}

internal fun parseDeviceAction(
    request: String,
    resolveAnchor: (com.jannahos.siraj.layer.PrayerAnchor) -> Long? = { anchor ->
        com.jannahos.App.instance?.let { com.jannahos.siraj.layer.PrayerAnchors.resolveOnDevice(it, anchor) }
    }
): Pair<SirajDeviceAction, String>? {
    val normalized = request.trim().lowercase().replace(Regex("\\s+"), " ")

    fun matches(vararg phrases: String) = phrases.any { normalized == it }

    return when {
        matches("enable do not disturb", "turn on do not disturb", "activate do not disturb") ->
            SirajDeviceAction.SetDoNotDisturb(true) to "Turn on Do Not Disturb?"

        matches("disable do not disturb", "turn off do not disturb", "turn off dnd") ->
            SirajDeviceAction.SetDoNotDisturb(false) to "Turn off Do Not Disturb and restore the previous interruption setting?"

        matches("enable salah shield", "turn on salah shield", "activate salah shield", "enable shield") ->
            SirajDeviceAction.SetSalahShield(true) to
                "Turn on Salah Shield? Non-urgent notifications will be held during each prayer window and returned afterwards."

        matches("disable salah shield", "turn off salah shield", "stop salah shield", "disable shield") ->
            SirajDeviceAction.SetSalahShield(false) to "Turn off Salah Shield?"

        matches(
            "pray now", "i'm going to pray", "i am going to pray", "im going to pray",
            "prepare my phone for prayer", "prepare my phone for salah", "going to pray"
        ) -> SirajDeviceAction.StartPrayNow(com.jannahos.siraj.layer.LayerSettings.PRAY_NOW_MINUTES) to
            "Hold notifications for ${com.jannahos.siraj.layer.LayerSettings.PRAY_NOW_MINUTES} minutes while you pray, then bring everything back?"

        com.jannahos.siraj.layer.PrayerAnchors.parseReminder(normalized) != null -> {
            val (anchor, title) = com.jannahos.siraj.layer.PrayerAnchors.parseReminder(normalized)!!
            val at = resolveAnchor(anchor)
            if (at != null && at > System.currentTimeMillis()) {
                val clock = SimpleDateFormat("EEE HH:mm", Locale.getDefault()).format(Date(at))
                SirajDeviceAction.ScheduleReminder(title = title, triggerAtMillis = at) to
                    "Remind you ${com.jannahos.siraj.layer.PrayerAnchors.describe(anchor)} ($clock): $title?"
            } else null
        }

        else -> {
            val reminder = Regex("""remind me in (\d{1,4}) minutes? to (.+)""")
                .matchEntire(normalized)
            if (reminder != null) {
                val minutes = reminder.groupValues[1].toIntOrNull()
                val title = reminder.groupValues[2].trim()
                if (minutes != null && minutes in 1..10080 && title.isNotBlank()) {
                    SirajDeviceAction.ScheduleReminder(
                        title = title,
                        triggerAtMillis = System.currentTimeMillis() + minutes * 60_000L
                    ) to "Schedule a reminder in $minutes minute(s): $title?"
                } else null
            } else null
        }
    }
}
internal fun parseDeviceActionSequence(
    request: String
): List<Pair<SirajDeviceAction, String>>? {
    val segments = request.trim().split(
        Regex("\\s+then\\s+", RegexOption.IGNORE_CASE)
    )
    if (segments.size < 2) return null
    val parsed = segments.map { segment -> parseDeviceAction(segment.trim()) }
    if (parsed.any { it == null }) return null
    return parsed.filterNotNull()
}


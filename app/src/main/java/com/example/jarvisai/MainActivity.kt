package com.example.jarvisai

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.hardware.camera2.CameraManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.view.Gravity
import android.graphics.Typeface
import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var listening = false
    private var torchOn = false
    private lateinit var statusText: TextView
    private lateinit var commandText: TextView
    private lateinit var micButton: Button

    private val audioPermission = Manifest.permission.RECORD_AUDIO
    private val cameraPermission = Manifest.permission.CAMERA

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        textToSpeech = TextToSpeech(this, this)
        buildScreen()
        prepareSpeechRecognizer()
        requestNeededPermissions()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 48, 28, 28)
            gravity = Gravity.TOP
        }

        val title = TextView(this).apply {
            text = "JARVIS AI"
            textSize = 30f
            typeface = Typeface.DEFAULT_BOLD
        }
        root.addView(title)

        statusText = TextView(this).apply {
            text = "음성 비서 준비 완료"
            textSize = 17f
            setPadding(0, 24, 0, 12)
        }
        root.addView(statusText)

        commandText = TextView(this).apply {
            text = "마이크 버튼을 누르고 말해 보세요.\n예: 유튜브 열어, 손전등 켜, 볼륨 높여"
            textSize = 16f
            setPadding(0, 12, 0, 24)
        }
        root.addView(commandText)

        micButton = Button(this).apply {
            text = "🎙️ 말하기"
            textSize = 18f
            setOnClickListener { startListening() }
        }
        root.addView(micButton)

        val scroll = ScrollView(this)
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 24, 0, 0)
        }
        addAction(actions, "손전등 켜기") { setTorch(true) }
        addAction(actions, "손전등 끄기") { setTorch(false) }
        addAction(actions, "Wi-Fi 설정 열기") { openSettings(Settings.ACTION_WIFI_SETTINGS) }
        addAction(actions, "블루투스 설정 열기") { openSettings(Settings.ACTION_BLUETOOTH_SETTINGS) }
        addAction(actions, "볼륨 높이기") { changeVolume(true) }
        addAction(actions, "볼륨 낮추기") { changeVolume(false) }
        addAction(actions, "현재 시간 말하기") { speakCurrentTime() }
        scroll.addView(actions)
        root.addView(scroll)

        setContentView(root)
    }

    private fun addAction(parent: LinearLayout, label: String, action: () -> Unit) {
        parent.addView(Button(this).apply {
            text = label
            setOnClickListener { action() }
        })
    }

    private fun requestNeededPermissions() {
        val missing = mutableListOf<String>()
        if (checkSelfPermission(audioPermission) != PackageManager.PERMISSION_GRANTED) {
            missing.add(audioPermission)
        }
        if (checkSelfPermission(cameraPermission) != PackageManager.PERMISSION_GRANTED) {
            missing.add(cameraPermission)
        }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), 100)
    }

    private fun prepareSpeechRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            statusText.text = "이 기기에서 음성 인식을 사용할 수 없어요."
            return
        }
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                statusText.text = "듣고 있어요..."
            }
            override fun onBeginningOfSpeech() { }
            override fun onRmsChanged(rmsdB: Float) { }
            override fun onBufferReceived(buffer: ByteArray?) { }
            override fun onEndOfSpeech() {
                statusText.text = "명령을 처리하고 있어요..."
            }
            override fun onError(error: Int) {
                listening = false
                statusText.text = "잘 듣지 못했어요. 다시 말해 주세요."
                micButton.isEnabled = true
            }
            override fun onResults(results: Bundle?) {
                listening = false
                micButton.isEnabled = true
                val words = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val command = words?.firstOrNull().orEmpty()
                commandText.text = "인식한 말: $command"
                handleCommand(command)
            }
            override fun onPartialResults(partialResults: Bundle?) { }
            override fun onEvent(eventType: Int, params: Bundle?) { }
        })
    }

    private fun startListening() {
        if (checkSelfPermission(audioPermission) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(audioPermission), 100)
            return
        }
        if (listening) return
        val recognizer = speechRecognizer ?: run {
            prepareSpeechRecognizer()
            speechRecognizer
        } ?: return

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ko-KR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        listening = true
        micButton.isEnabled = false
        recognizer.startListening(intent)
    }

    private fun handleCommand(raw: String) {
        val command = raw.lowercase(Locale.KOREAN).replace(" ", "")
        when {
            command.contains("손전등") || command.contains("플래시") -> {
                if (command.contains("꺼") || command.contains("끄")) setTorch(false)
                else setTorch(true)
            }
            command.contains("볼륨") || command.contains("소리") -> {
                when {
                    command.contains("높") || command.contains("올려") || command.contains("크게") -> changeVolume(true)
                    command.contains("낮") || command.contains("내려") || command.contains("작게") -> changeVolume(false)
                    else -> respond("볼륨을 높일지 낮출지 말해 주세요.")
                }
            }
            command.contains("와이파이") || command.contains("wifi") -> openSettings(Settings.ACTION_WIFI_SETTINGS)
            command.contains("블루투스") -> openSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
            command.contains("시간") || command.contains("몇시") -> speakCurrentTime()
            else -> launchMatchingApp(raw)
        }
    }

    private fun launchMatchingApp(spoken: String) {
        val pm = packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)

        // 음성 명령에서 실행 동사를 제거하고 공백/기호 차이를 정리합니다.
        val query = spoken.lowercase(Locale.KOREAN)
            .replace(Regex("(앱을|앱|열어주세요|열어줘|열어|실행해줘|실행해|실행|켜줘|켜|들어가줘|들어가|띄워줘|띄워|열기)"), "")
            .replace(Regex("[^가-힣a-z0-9]"), "")
            .trim()

        if (query.isBlank()) {
            respond("실행할 앱 이름을 말해 주세요.")
            return
        }

        // 흔히 쓰는 별칭을 실제 앱 표시 이름과 연결합니다.
        val aliases = mapOf(
            "인스타" to listOf("instagram", "인스타그램"),
            "인스타그램" to listOf("instagram", "인스타그램"),
            "유튜브" to listOf("youtube", "유튜브"),
            "크롬" to listOf("chrome", "크롬"),
            "카톡" to listOf("카카오톡", "kakaotalk"),
            "카카오톡" to listOf("카카오톡", "kakaotalk"),
            "갤러리" to listOf("갤러리", "gallery"),
            "사진" to listOf("사진", "photos", "gallery"),
            "전화" to listOf("전화", "phone"),
            "문자" to listOf("메시지", "messages"),
            "설정" to listOf("설정", "settings"),
            "카메라" to listOf("카메라", "camera"),
            "지도" to listOf("지도", "maps"),
            "플레이스토어" to listOf("play스토어", "playstore", "googleplay")
        )
        val candidates = aliases[query].orEmpty() + listOf(query)

        val match = apps.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase(Locale.KOREAN)
                .replace(Regex("[^가-힣a-z0-9]"), "")
            candidates.any { candidate ->
                val normalized = candidate.lowercase(Locale.KOREAN)
                    .replace(Regex("[^가-힣a-z0-9]"), "")
                normalized.isNotBlank() && (label == normalized || label.contains(normalized) || normalized.contains(label))
            }
        }

        if (match != null) {
            val launch = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
            if (launch != null) {
                respond("${match.loadLabel(pm)} 실행할게요.")
                startActivity(launch)
                return
            }
        }

        // 앱 표시 이름 검색이 실패한 경우 별칭 패키지로 한 번 더 확인합니다.
        val packageAliases = mapOf(
            "인스타" to "com.instagram.android",
            "인스타그램" to "com.instagram.android",
            "유튜브" to "com.google.android.youtube",
            "크롬" to "com.android.chrome",
            "카카오톡" to "com.kakao.talk",
            "카톡" to "com.kakao.talk",
            "틱톡" to "com.zhiliaoapp.musically"
        )
        val packageName = packageAliases[query]
        val launch = packageName?.let { pm.getLaunchIntentForPackage(it) }
        if (launch != null) {
            respond("$query 실행할게요.")
            startActivity(launch)
            return
        }

        respond("'$spoken' 앱을 찾지 못했어요. 앱이 설치되어 있는지 확인해 주세요.")
    }

    private fun setTorch(enabled: Boolean) {
        if (checkSelfPermission(cameraPermission) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(cameraPermission), 101)
            respond("손전등 권한을 허용해 주세요.")
            return
        }
        try {
            val manager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (cameraId == null) {
                respond("손전등을 사용할 수 없는 기기예요.")
                return
            }
            manager.setTorchMode(cameraId, enabled)
            torchOn = enabled
            respond(if (enabled) "손전등을 켰어요." else "손전등을 껐어요.")
        } catch (_: Exception) {
            respond("손전등을 제어하지 못했어요.")
        }
    }

    private fun changeVolume(up: Boolean) {
        val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
            AudioManager.FLAG_SHOW_UI
        )
        respond(if (up) "미디어 볼륨을 높였어요." else "미디어 볼륨을 낮췄어요.")
    }

    private fun openSettings(action: String) {
        startActivity(Intent(action))
        respond("설정 화면을 열게요.")
    }

    private fun speakCurrentTime() {
        val time = SimpleDateFormat("a h시 m분", Locale.KOREAN).format(Date())
        respond("현재 시간은 $time 이에요.")
    }

    private fun respond(message: String) {
        statusText.text = message
        textToSpeech?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis-response")
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            textToSpeech?.language = Locale.KOREAN
        }
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        super.onDestroy()
    }
}

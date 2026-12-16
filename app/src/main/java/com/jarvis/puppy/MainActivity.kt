package com.jarvis.puppy

import android.Manifest
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.Movie
import android.os.SystemClock
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var puppy: PuppyGifView
    private lateinit var halo: View
    private var speech: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private val handler = Handler(Looper.getMainLooper())
    private var permissionAsked = false
    private var motionAnimator: ValueAnimator? = null
    private var blinkAnimator: ValueAnimator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        puppy = PuppyGifView(this).apply {
            contentDescription = "JARVIS animated puppy with moving tail, blinking eyes and natural motion"
            cameraDistance = 12000f
        }
        val root = android.widget.FrameLayout(this).apply {
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(5, 8, 18), Color.rgb(13, 20, 34), Color.rgb(4, 7, 15))
            )
        }
        halo = View(this).apply {
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                gradientType = android.graphics.drawable.GradientDrawable.RADIAL_GRADIENT
                gradientRadius = resources.displayMetrics.widthPixels * 0.48f
                setGradientCenter(0.5f, 0.5f)
                colors = intArrayOf(0x553B82F6, 0x223B82F6, 0x003B82F6)
            }
            alpha = 0.62f
        }
        val haloSize = (resources.displayMetrics.widthPixels * 0.92f).toInt()
        root.addView(halo, android.widget.FrameLayout.LayoutParams(haloSize, haloSize, android.view.Gravity.CENTER))
        root.addView(puppy, android.widget.FrameLayout.LayoutParams((resources.displayMetrics.widthPixels * 0.84f).toInt(), (resources.displayMetrics.heightPixels * 0.66f).toInt(), android.view.Gravity.CENTER))
        setContentView(root)
        startPuppyMotion()
        tts = TextToSpeech(this, this)
        requestMic()
    }

    // Soft breathing/bobbing motion with a slow, natural rhythm.
    private fun startPuppyMotion() {
        motionAnimator?.cancel()
        ValueAnimator.ofFloat(0.48f, 0.78f).apply {
            duration = 4200L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { halo.alpha = it.animatedValue as Float }
            start()
        }
        motionAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 3600L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { a ->
                val t = a.animatedValue as Float
                puppy.scaleX = 1f + 0.018f * t
                puppy.scaleY = 1f + 0.024f * t
                puppy.translationY = -5f * t
                puppy.rotation = -0.35f + 0.7f * t
            }
            start()
        }
        scheduleSoftBlink()
    }

    // A brief soft blink cue; the image remains visible throughout.
    private fun scheduleSoftBlink() {
        handler.postDelayed({
            if (isFinishing || !::puppy.isInitialized) return@postDelayed
            blinkAnimator?.cancel()
            blinkAnimator = ValueAnimator.ofFloat(1f, 0.90f, 1f).apply {
                duration = 150L
                interpolator = AccelerateDecelerateInterpolator()
                addUpdateListener { puppy.alpha = it.animatedValue as Float }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) { puppy.alpha = 1f }
                })
                start()
            }
            scheduleSoftBlink()
        }, 3600L)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale("hi", "IN"))
            tts?.setSpeechRate(0.96f)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) tts?.setLanguage(Locale.getDefault())
        }
    }

    private fun requestMic() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startListening()
        else if (!permissionAsked) { permissionAsked = true; requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 41) }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 41 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startListening()
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { speak("आवाज़ पहचानने की सेवा उपलब्ध नहीं है"); return }
        if (speech == null) speech = SpeechRecognizer.createSpeechRecognizer(this)
        speech?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) { restartListening() }
            override fun onResults(results: Bundle?) {
                val words = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (words.isNotBlank()) handleCommand(words.lowercase(Locale("hi", "IN")))
                restartListening()
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        listenOnce()
    }

    private fun listenOnce() {
        if (isFinishing || checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        try { speech?.startListening(intent) } catch (_: Exception) { restartListening() }
    }

    private fun restartListening() { handler.postDelayed({ if (!isFinishing) listenOnce() }, 700) }

    private fun handleCommand(command: String) {
        when {
            listOf("कैमरा", "camera", "फोटो", "तस्वीर").any { command.contains(it) } -> { speak("कैमरा खोल रहा हूँ"); launchIntent(Intent("android.media.action.IMAGE_CAPTURE")) }
            listOf("वीडियो", "video", "रिकॉर्ड").any { command.contains(it) } -> { speak("वीडियो कैमरा खोल रहा हूँ"); launchIntent(Intent("android.media.action.VIDEO_CAPTURE")) }
            command.contains("इंस्टाग्राम") || command.contains("instagram") -> openApp("com.instagram.android")
            command.contains("यूट्यूब") || command.contains("youtube") -> openApp("com.google.android.youtube")
            command.contains("फेसबुक") || command.contains("facebook") -> openApp("com.facebook.katana")
            command.contains("नमस्ते") || command.contains("हेलो") || command.contains("hello") -> speak("नमस्ते! बताइए, मैं आपकी क्या मदद करूँ?")
            else -> {
                val apps = packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
                val match = apps.firstOrNull { app ->
                    val label = packageManager.getApplicationLabel(app).toString().lowercase(Locale("hi", "IN"))
                    label.isNotBlank() && command.contains(label)
                }
                if (match != null && match.packageName != packageName) {
                    speak("खोल रहा हूँ")
                    packageManager.getLaunchIntentForPackage(match.packageName)?.let { launchIntent(it) }
                }
            }
        }
    }

    private fun openApp(packageName: String) {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        if (intent == null) speak("यह ऐप फोन में इंस्टॉल नहीं है") else { speak("ऐप खोल रहा हूँ"); launchIntent(intent) }
    }

    private fun launchIntent(intent: Intent) {
        try { intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(intent) } catch (_: Exception) { speak("यह ऐप नहीं खुल पाया") }
    }

    private fun speak(message: String) { tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply") }

    override fun onResume() {
        super.onResume()
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED && speech != null) restartListening()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        motionAnimator?.cancel()
        blinkAnimator?.cancel()
        speech?.destroy(); tts?.stop(); tts?.shutdown()
        super.onDestroy()
    }
}


/** Draws the animated puppy GIF smoothly and continuously. */
private class PuppyGifView(context: android.content.Context) : View(context) {
    private val movie: Movie? = try {
        context.assets.open("puppy.gif").use { Movie.decodeStream(it) }
    } catch (_: Exception) { null }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val gif = movie ?: return
        val duration = if (gif.duration() > 0) gif.duration() else 1000
        gif.setTime((SystemClock.uptimeMillis() % duration).toInt())
        val scale = minOf(width.toFloat() / gif.width(), height.toFloat() / gif.height())
        val dx = (width - gif.width() * scale) / 2f
        val dy = (height - gif.height() * scale) / 2f
        val save = canvas.save()
        canvas.translate(dx, dy)
        canvas.scale(scale, scale)
        gif.draw(canvas, 0f, 0f)
        canvas.restoreToCount(save)
        postInvalidateOnAnimation()
    }
}

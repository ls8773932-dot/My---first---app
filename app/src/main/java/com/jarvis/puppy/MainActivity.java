package com.jarvis.puppy;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Locale;

public final class MainActivity extends Activity implements TextToSpeech.OnInitListener {
    private static final int MIC_REQUEST = 41;
    private final Handler main = new Handler(Looper.getMainLooper());
    private SpeechRecognizer speech;
    private TextToSpeech voice;
    private TextView state, transcript;
    private View halo;
    private boolean destroyed;
    private boolean speaking;
    private int retryMs = 1000;

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512);
        getWindow().setNavigationBarColor(Color.rgb(5, 9, 18));
        buildScreen();
        voice = new TextToSpeech(this, this);
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            state.setText("वॉइस सेवा उपलब्ध नहीं है");
        } else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            beginListening();
        } else {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, MIC_REQUEST);
        }
    }

    private int dp(float n) { return (int)(n * getResources().getDisplayMetrics().density + .5f); }
    private GradientDrawable shape(int color, int stroke, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(Typeface.create("sans-serif-" + (bold ? "medium" : "regular"), Typeface.NORMAL));
        return t;
    }

    private void buildScreen() {
        FrameLayout root = new FrameLayout(this);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF050914, 0xFF0B1729, 0xFF080D19});
        root.setBackground(bg);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setPadding(dp(25), dp(28), dp(25), dp(24));
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));

        TextView brand = text("J A R V I S", 20, 0xFFF0F5FF, true);
        brand.setLetterSpacing(.24f);
        page.addView(brand);
        TextView tagline = text("PERSONAL AI ASSISTANT", 9, 0xFF8CA6C9, false);
        tagline.setLetterSpacing(.22f);
        LinearLayout.LayoutParams tagP = new LinearLayout.LayoutParams(-1, -2);
        tagP.topMargin = dp(7); page.addView(tagline, tagP);

        FrameLayout stage = new FrameLayout(this);
        LinearLayout.LayoutParams stageP = new LinearLayout.LayoutParams(-1, 0, 1f);
        stageP.topMargin = dp(12); stageP.bottomMargin = dp(8);
        page.addView(stage, stageP);

        halo = new View(this);
        GradientDrawable glow = new GradientDrawable();
        glow.setShape(GradientDrawable.OVAL);
        glow.setColor(0x223A8BDE);
        halo.setBackground(glow);
        stage.addView(halo, new FrameLayout.LayoutParams(dp(290), dp(290), Gravity.CENTER));

        ImageView dog = new ImageView(this);
        dog.setImageResource(R.drawable.puppy);
        dog.setScaleType(ImageView.ScaleType.FIT_CENTER);
        stage.addView(dog, new FrameLayout.LayoutParams(dp(300), dp(330), Gravity.CENTER));
        ValueAnimator breathe = ValueAnimator.ofFloat(0f, 1f);
        breathe.setDuration(2600); breathe.setRepeatCount(ValueAnimator.INFINITE);
        breathe.setRepeatMode(ValueAnimator.REVERSE);
        breathe.addUpdateListener(a -> {
            float v = (float)a.getAnimatedValue();
            float s = .99f + .018f * v;
            dog.setScaleX(s); dog.setScaleY(s);
            halo.setAlpha(.55f + .25f * v);
            halo.setScaleX(1f + .06f * v); halo.setScaleY(1f + .06f * v);
        });
        breathe.start();

        state = text("माइक्रोफ़ोन शुरू हो रहा है…", 16, 0xFFF1F5FC, true);
        page.addView(state);
        transcript = text("“नमस्ते JARVIS” बोलकर शुरू करें", 13, 0xFF91A7C4, false);
        LinearLayout.LayoutParams trP = new LinearLayout.LayoutParams(-1, -2);
        trP.topMargin = dp(9); trP.bottomMargin = dp(18);
        page.addView(transcript, trP);

        LinearLayout statusCard = new LinearLayout(this);
        statusCard.setGravity(Gravity.CENTER);
        statusCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        statusCard.setBackground(shape(0x33223855, 0x554C6B91, 18));
        TextView features = text("  ◉  VOICE     •     CAMERA     •     APPS  ", 10, 0xFFB7C9E0, true);
        statusCard.addView(features);
        page.addView(statusCard, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
    }

    @Override public void onInit(int result) {
        if (result == TextToSpeech.SUCCESS && voice != null) {
            int lang = voice.setLanguage(new Locale("hi", "IN"));
            voice.setSpeechRate(.94f);
            if (lang == TextToSpeech.LANG_MISSING_DATA || lang == TextToSpeech.LANG_NOT_SUPPORTED)
                state.setText("फोन में Hindi Text-to-Speech डाउनलोड करें");
        }
    }

    @Override public void onRequestPermissionsResult(int request, String[] p, int[] grants) {
        super.onRequestPermissionsResult(request, p, grants);
        if (request == MIC_REQUEST && grants.length > 0 && grants[0] == PackageManager.PERMISSION_GRANTED) beginListening();
        else if (request == MIC_REQUEST) state.setText("माइक्रोफ़ोन अनुमति दें");
    }

    private void beginListening() {
        if (destroyed || isFinishing()) return;
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { state.setText("Speech recognition उपलब्ध नहीं"); return; }
        if (speech == null) speech = SpeechRecognizer.createSpeechRecognizer(this);
        speech.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle b) { retryMs = 1000; state.setText("मैं सुन रहा हूँ"); }
            @Override public void onBeginningOfSpeech() { state.setText("सुन रहा हूँ…"); }
            @Override public void onRmsChanged(float rms) { if (halo != null) halo.setAlpha(Math.min(.95f, .55f + Math.max(0, rms) / 35f)); }
            @Override public void onBufferReceived(byte[] b) {}
            @Override public void onEndOfSpeech() { state.setText("समझ रहा हूँ…"); }
            @Override public void onError(int error) { queueRestart(); }
            @Override public void onResults(Bundle b) {
                ArrayList<String> results = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                String heard = results == null || results.isEmpty() ? "" : results.get(0);
                if (!heard.isEmpty()) { transcript.setText("“" + heard + "”"); command(heard.toLowerCase(new Locale("hi", "IN"))); }
                queueRestart();
            }
            @Override public void onPartialResults(Bundle b) {}
            @Override public void onEvent(int event, Bundle b) {}
        });
        listen();
    }

    private void listen() {
        if (destroyed || isFinishing() || checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return;
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN");
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN");
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
        try { speech.startListening(i); } catch (RuntimeException e) { queueRestart(); }
    }
    private void queueRestart() {
        main.removeCallbacks(restart);
        if (destroyed) return;
        main.postDelayed(restart, retryMs);
        retryMs = Math.min(6000, retryMs * 2);
    }
    private final Runnable restart = () -> { if (!destroyed) listen(); };

    private boolean has(String s, String... words) {
        for (String w : words) if (s.contains(w)) return true;
        return false;
    }
    private void command(String s) {
        if (has(s, "नमस्ते", "हेलो", "hello", "जार्विस")) { say("जी, बताइए। मैं सुन रहा हूँ।"); state.setText("आपकी मदद के लिए तैयार"); return; }
        if (has(s, "कैमरा", "camera", "फोटो", "तस्वीर")) { say("कैमरा खोल रहा हूँ"); open(new Intent("android.media.action.IMAGE_CAPTURE")); return; }
        if (has(s, "वीडियो", "video", "रिकॉर्ड")) { say("वीडियो कैमरा खोल रहा हूँ"); open(new Intent("android.media.action.VIDEO_CAPTURE")); return; }
        if (has(s, "इंस्टाग्राम", "instagram")) { openApp("com.instagram.android", "Instagram"); return; }
        if (has(s, "यूट्यूब", "youtube")) { openApp("com.google.android.youtube", "YouTube"); return; }
        if (has(s, "फेसबुक", "facebook")) { openApp("com.facebook.katana", "Facebook"); return; }
        String pkg = findApp(s);
        if (pkg != null) { say("ऐप खोल रहा हूँ"); open(getPackageManager().getLaunchIntentForPackage(pkg)); }
        else { say("माफ़ कीजिए, यह कमांड समझ नहीं आया"); state.setText("कमांड दोबारा बोलें"); }
    }
    private String findApp(String spoken) {
        PackageManager pm = getPackageManager();
        for (ApplicationInfo app : pm.getInstalledApplications(PackageManager.GET_META_DATA)) {
            if (app.packageName.equals(getPackageName())) continue;
            String label = pm.getApplicationLabel(app).toString().toLowerCase(new Locale("hi", "IN"));
            if (label.length() > 2 && (spoken.contains(label) || label.contains(spoken))) return app.packageName;
        }
        return null;
    }
    private void openApp(String pkg, String label) {
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) say(label + " फोन में इंस्टॉल नहीं है");
        else { say(label + " खोल रहा हूँ"); open(i); }
    }
    private void open(Intent i) {
        if (i == null) { say("यह ऐप नहीं खुल पाया"); return; }
        try { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i); }
        catch (Exception e) { say("ऐप खोलने में समस्या आई"); }
    }
    private void say(String message) {
        if (voice != null) voice.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis-" + System.currentTimeMillis());
    }

    @Override protected void onResume() {
        super.onResume();
        if (speech != null && checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) queueRestart();
    }
    @Override protected void onPause() {
        main.removeCallbacks(restart);
        if (speech != null) { try { speech.cancel(); } catch (Exception ignored) {} }
        super.onPause();
    }
    @Override protected void onDestroy() {
        destroyed = true; main.removeCallbacksAndMessages(null);
        if (speech != null) { speech.destroy(); speech = null; }
        if (voice != null) { voice.stop(); voice.shutdown(); voice = null; }
        super.onDestroy();
    }
}
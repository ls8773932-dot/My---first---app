package com.jarvis.puppy;

import android.Manifest;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.util.Base64;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Locale;

public final class MainActivity extends Activity implements TextToSpeech.OnInitListener {
    private static final int MIC_REQUEST = 41;
    private final Handler main = new Handler(Looper.getMainLooper());
    private SpeechRecognizer speech;
    private TextToSpeech voice;
    private ImageView puppy;
    private TextView state, transcript, micStatus, micToggle;
    private View halo;
    private ValueAnimator haloPulse, idleMotion;
    private boolean destroyed, ttsReady, resumed, muted, reacting;
    private int retryMs = 1000;

    private int dp(float n) {
        return (int) (n * getResources().getDisplayMetrics().density + .5f);
    }

    private GradientDrawable shape(int color, int stroke, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(Typeface.create("sans-serif-" + (bold ? "medium" : "regular"), Typeface.NORMAL));
        return t;
    }

    private void addAction(LinearLayout row, String label, Runnable run) {
        TextView b = text(label, 10, 0xFFE5F1FF, true);
        b.setPadding(dp(5), dp(12), dp(5), dp(12));
        b.setBackground(shape(0xFF10243B, 0xFF315779, 13));
        b.setClickable(true);
        b.setFocusable(true);
        b.setOnClickListener(v -> run.run());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f);
        p.setMargins(dp(3), 0, dp(3), 0);
        row.addView(b, p);
    }

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512);
        getWindow().setNavigationBarColor(0xFF050914);
        buildScreen();
        voice = new TextToSpeech(this, this);
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            state.setText("फोन में Speech Recognition सेवा उपलब्ध नहीं है");
        } else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            beginListening();
        } else {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, MIC_REQUEST);
        }
    }

    private void buildScreen() {
        FrameLayout root = new FrameLayout(this);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF030812, 0xFF0A1A2D, 0xFF050A14}));

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setPadding(dp(20), dp(22), dp(20), dp(14));
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));

        TextView brand = text("J A R V I S", 23, 0xFFF2F7FF, true);
        brand.setLetterSpacing(.24f);
        page.addView(brand);

        TextView sub = text("PERSONAL AI  •  VOICE INTERFACE", 9, 0xFF7FA6CE, true);
        sub.setLetterSpacing(.16f);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = dp(4);
        page.addView(sub, sp);

        FrameLayout stage = new FrameLayout(this);
        LinearLayout.LayoutParams stageP = new LinearLayout.LayoutParams(-1, 0, 1f);
        stageP.topMargin = dp(5);
        stageP.bottomMargin = dp(2);
        page.addView(stage, stageP);

        halo = new View(this);
        GradientDrawable glow = new GradientDrawable();
        glow.setShape(GradientDrawable.OVAL);
        glow.setColor(0x223A9CEB);
        glow.setStroke(dp(1), 0x553B9BE0);
        halo.setBackground(glow);
        stage.addView(halo, new FrameLayout.LayoutParams(dp(286), dp(286), Gravity.CENTER));

        puppy = new ImageView(this) {
            @Override public boolean performClick() {
                super.performClick();
                return true;
            }
        };
        puppy.setImageBitmap(loadPuppy());
        puppy.setScaleType(ImageView.ScaleType.FIT_CENTER);
        puppy.setContentDescription("Realistic Golden Retriever puppy. Tap to play.");
        puppy.setFocusable(true);
        stage.addView(puppy, new FrameLayout.LayoutParams(dp(286), dp(430), Gravity.CENTER));

        final long[] touchStart = {0L};
        puppy.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                touchStart[0] = SystemClock.uptimeMillis();
                stopIdleMotion();
                return true;
            }
            if (event.getAction() == MotionEvent.ACTION_UP) {
                long held = SystemClock.uptimeMillis() - touchStart[0];
                float x = event.getX() / Math.max(1f, v.getWidth());
                v.performClick();
                if (held > 650) react(3);
                else if (x < .30f) react(1);
                else if (x > .70f) react(2);
                else react(0);
                return true;
            }
            return event.getAction() == MotionEvent.ACTION_CANCEL;
        });

        haloPulse = ValueAnimator.ofFloat(0f, 1f);
        haloPulse.setDuration(2400);
        haloPulse.setRepeatCount(ValueAnimator.INFINITE);
        haloPulse.setRepeatMode(ValueAnimator.REVERSE);
        haloPulse.addUpdateListener(a -> {
            float v = (float) a.getAnimatedValue();
            halo.setAlpha(.52f + .38f * v);
            halo.setScaleX(1f + .08f * v);
            halo.setScaleY(1f + .08f * v);
        });
        haloPulse.start();
        startIdleMotion();

        state = text("JARVIS तैयार हो रहा है…", 16, 0xFFF3F7FF, true);
        page.addView(state);

        transcript = text("Puppy को छूकर खेलें • “नमस्ते JARVIS” बोलें", 11, 0xFF91AFCF, false);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
        tp.topMargin = dp(6);
        tp.bottomMargin = dp(9);
        page.addView(transcript, tp);

        LinearLayout mic = new LinearLayout(this);
        mic.setGravity(Gravity.CENTER);
        mic.setPadding(dp(12), dp(9), dp(12), dp(9));
        mic.setBackground(shape(0x332A79B8, 0x664CA8ED, 16));
        micStatus = text("◉   VOICE LISTENING   •   हिंदी", 10, 0xFFB9DFFF, true);
        mic.addView(micStatus);
        page.addView(mic, new LinearLayout.LayoutParams(-1, -2));

        micToggle = text("MICROPHONE ON / OFF", 10, 0xFF9BC9F2, true);
        micToggle.setPadding(dp(14), dp(9), dp(14), dp(9));
        micToggle.setBackground(shape(0xFF0B1728, 0xFF315779, 12));
        LinearLayout.LayoutParams mtp = new LinearLayout.LayoutParams(-1, -2);
        mtp.topMargin = dp(7);
        page.addView(micToggle, mtp);
        micToggle.setOnClickListener(v -> {
            muted = !muted;
            if (muted) {
                main.removeCallbacks(restart);
                if (speech != null) speech.cancel();
                micStatus.setText("◉   MICROPHONE OFF");
                state.setText("माइक्रोफोन बंद है");
                micToggle.setText("MICROPHONE चालू करें");
            } else {
                micToggle.setText("MICROPHONE ON / OFF");
                beginListening();
            }
        });

        LinearLayout row1 = new LinearLayout(this);
        row1.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
        rp.topMargin = dp(10);
        page.addView(row1, rp);
        addAction(row1, "📷 PHOTO", this::openCamera);
        addAction(row1, "🎥 VIDEO", this::openCamera);
        addAction(row1, "▦ ALL APPS", this::showApps);

        LinearLayout row2 = new LinearLayout(this);
        row2.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams r2p = new LinearLayout.LayoutParams(-1, -2);
        r2p.topMargin = dp(7);
        page.addView(row2, r2p);
        addAction(row2, "▶ YOUTUBE", () -> openApp("com.google.android.youtube", "YouTube"));
        addAction(row2, "◎ INSTAGRAM", () -> openApp("com.instagram.android", "Instagram"));
        addAction(row2, "f FACEBOOK", () -> openApp("com.facebook.katana", "Facebook"));

        TextView foot = text("JARVIS  /  PERSONAL DEVICE ASSISTANT", 8, 0xFF58799B, false);
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-1, -2);
        fp.topMargin = dp(9);
        page.addView(foot, fp);
        setContentView(root);
    }

    private Bitmap loadPuppy() {
        try (InputStream in = getAssets().open("puppy_photo.b64");
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = in.read(buffer)) > 0) out.write(buffer, 0, count);
            String encoded = new String(out.toByteArray(), StandardCharsets.US_ASCII).trim();
            byte[] image = Base64.decode(encoded, Base64.DEFAULT);
            Bitmap bitmap = BitmapFactory.decodeByteArray(image, 0, image.length);
            if (bitmap != null) return bitmap;
        } catch (Exception ignored) { }
        return BitmapFactory.decodeResource(getResources(), R.drawable.puppy);
    }

    private void startIdleMotion() {
        if (destroyed || puppy == null || reacting) return;
        stopIdleMotion();
        idleMotion = ValueAnimator.ofFloat(0f, 1f);
        idleMotion.setDuration(2200);
        idleMotion.setRepeatCount(ValueAnimator.INFINITE);
        idleMotion.setRepeatMode(ValueAnimator.REVERSE);
        idleMotion.setInterpolator(new AccelerateDecelerateInterpolator());
        idleMotion.addUpdateListener(a -> {
            if (puppy == null || reacting) return;
            float v = (float) a.getAnimatedValue();
            puppy.setTranslationY(-dp(5) * v);
            puppy.setScaleX(1f + .012f * v);
            puppy.setScaleY(1f + .012f * v);
        });
        idleMotion.start();
    }

    private void stopIdleMotion() {
        if (idleMotion != null) {
            idleMotion.cancel();
            idleMotion = null;
        }
    }

    // Reactions are visual body gestures; this still-image asset has no separately rigged tail or eyelids.
    private void react(int type) {
        if (puppy == null || destroyed) return;
        stopIdleMotion();
        reacting = true;
        puppy.animate().cancel();
        puppy.setTranslationY(0f);
        puppy.setRotation(0f);
        puppy.setRotationY(0f);
        puppy.setScaleX(1f);
        puppy.setScaleY(1f);

        AnimatorSet set = new AnimatorSet();
        if (type == 0) {
            set.playTogether(
                    ObjectAnimator.ofFloat(puppy, View.TRANSLATION_Y, 0f, -dp(30), 0f),
                    ObjectAnimator.ofFloat(puppy, View.SCALE_X, 1f, 1.07f, .97f, 1f),
                    ObjectAnimator.ofFloat(puppy, View.SCALE_Y, 1f, .94f, 1.06f, 1f));
            state.setText("वाह! चलो खेलते हैं!");
            say("याय! चलो खेलते हैं");
        } else if (type == 1) {
            set.playTogether(
                    ObjectAnimator.ofFloat(puppy, View.ROTATION, 0f, -7f, 7f, -6f, 6f, 0f),
                    ObjectAnimator.ofFloat(puppy, View.TRANSLATION_Y, 0f, -dp(5), 0f));
            state.setText("Puppy खुश होकर हिल रहा है");
            say("मैं खुश हूँ");
        } else if (type == 2) {
            set.playTogether(
                    ObjectAnimator.ofFloat(puppy, View.ROTATION, 0f, 9f, -7f, 0f),
                    ObjectAnimator.ofFloat(puppy, View.ROTATION_Y, 0f, 10f, -8f, 0f));
            state.setText("Puppy आपको देखकर उत्सुक है");
            say("जी, बताइए");
        } else {
            set.playTogether(
                    ObjectAnimator.ofFloat(puppy, View.SCALE_X, 1f, 1.09f, 1f),
                    ObjectAnimator.ofFloat(puppy, View.SCALE_Y, 1f, 1.09f, 1f),
                    ObjectAnimator.ofFloat(puppy, View.ROTATION, 0f, -4f, 4f, 0f));
            state.setText("Puppy को प्यार मिला ❤️");
            say("धन्यवाद! मुझे बहुत अच्छा लगा");
        }
        set.setDuration(type == 1 ? 720 : 620);
        set.setInterpolator(new AccelerateDecelerateInterpolator());
        set.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (puppy == null || destroyed) return;
                reacting = false;
                puppy.setTranslationY(0f);
                puppy.setRotation(0f);
                puppy.setRotationY(0f);
                puppy.setScaleX(1f);
                puppy.setScaleY(1f);
                main.postDelayed(() -> startIdleMotion(), 250);
            }
        });
        set.start();
    }

    @Override public void onInit(int result) {
        if (result == TextToSpeech.SUCCESS && voice != null) {
            int language = voice.setLanguage(new Locale("hi", "IN"));
            voice.setSpeechRate(.94f);
            ttsReady = language != TextToSpeech.LANG_MISSING_DATA
                    && language != TextToSpeech.LANG_NOT_SUPPORTED;
            if (!ttsReady) state.setText("फोन में Hindi Text-to-Speech voice डाउनलोड करें");
        }
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] grants) {
        super.onRequestPermissionsResult(request, permissions, grants);
        if (request == MIC_REQUEST && grants.length > 0
                && grants[0] == PackageManager.PERMISSION_GRANTED) {
            beginListening();
        } else if (request == MIC_REQUEST) {
            state.setText("माइक्रोफ़ोन permission दें");
        }
    }

    private void beginListening() {
        if (destroyed || isFinishing() || muted) return;
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            state.setText("Speech Recognition उपलब्ध नहीं");
            return;
        }
        if (speech == null) speech = SpeechRecognizer.createSpeechRecognizer(this);
        speech.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle b) {
                retryMs = 1000;
                state.setText("मैं सुन रहा हूँ");
                micStatus.setText("◉   MICROPHONE ACTIVE   •   हिंदी");
            }
            @Override public void onBeginningOfSpeech() { state.setText("सुन रहा हूँ…"); }
            @Override public void onRmsChanged(float rms) {
                if (halo != null) halo.setAlpha(Math.min(.98f, .55f + Math.max(0, rms) / 35f));
            }
            @Override public void onBufferReceived(byte[] b) { }
            @Override public void onEndOfSpeech() { state.setText("कमांड समझ रहा हूँ…"); }
            @Override public void onError(int error) { queueRestart(); }
            @Override public void onResults(Bundle b) {
                ArrayList<String> matches = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                String spoken = matches == null || matches.isEmpty() ? "" : matches.get(0);
                if (!spoken.isEmpty()) {
                    transcript.setText("“" + spoken + "”");
                    command(spoken.toLowerCase(new Locale("hi", "IN")));
                }
                queueRestart();
            }
            @Override public void onPartialResults(Bundle b) { }
            @Override public void onEvent(int event, Bundle b) { }
        });
        listen();
    }

    private void listen() {
        if (destroyed || isFinishing() || !resumed || muted
                || checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return;
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN");
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN");
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
        try {
            speech.startListening(intent);
        } catch (RuntimeException e) {
            queueRestart();
        }
    }

    private void queueRestart() {
        main.removeCallbacks(restart);
        if (destroyed || !resumed || muted) return;
        main.postDelayed(restart, retryMs);
        retryMs = Math.min(6000, retryMs * 2);
    }

    private final Runnable restart = () -> {
        if (!destroyed) listen();
    };

    private boolean has(String spoken, String... words) {
        for (String word : words) if (spoken.contains(word)) return true;
        return false;
    }

    private void command(String spoken) {
        if (has(spoken, "कूदो", "jump", "उछलो")) { react(0); return; }
        if (has(spoken, "पूँछ हिलाओ", "पूंछ हिलाओ", "नाचो", "wag")) { react(1); return; }
        if (has(spoken, "इधर देखो", "देखो", "hello", "हेलो", "नमस्ते", "जार्विस")) {
            react(2);
            say("जी, बताइए। मैं सुन रहा हूँ।");
            return;
        }
        if (has(spoken, "कैमरा", "camera", "फोटो", "तस्वीर")) {
            say("JARVIS कैमरा खोल रहा हूँ");
            openCamera();
            return;
        }
        if (has(spoken, "वीडियो", "video", "रिकॉर्ड")) {
            say("JARVIS वीडियो कैमरा खोल रहा हूँ");
            openCamera();
            return;
        }
        if (has(spoken, "इंस्टाग्राम", "instagram")) { openApp("com.instagram.android", "Instagram"); return; }
        if (has(spoken, "यूट्यूब", "youtube")) { openApp("com.google.android.youtube", "YouTube"); return; }
        if (has(spoken, "फेसबुक", "facebook")) { openApp("com.facebook.katana", "Facebook"); return; }
        if (has(spoken, "सभी ऐप", "all apps", "एप्लिकेशन")) { showApps(); return; }

        String pkg = findApp(spoken);
        if (pkg != null) {
            say("ऐप खोल रहा हूँ");
            open(getPackageManager().getLaunchIntentForPackage(pkg));
        } else {
            say("माफ़ कीजिए, यह कमांड समझ नहीं आया");
            state.setText("कमांड दोबारा बोलें");
        }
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

    private void openCamera() {
        try {
            startActivity(new Intent(this, CameraActivity.class));
        } catch (Exception e) {
            say("कैमरा खोलने में समस्या आई");
        }
    }

    private void openApp(String packageName, String label) {
        Intent intent = getPackageManager().getLaunchIntentForPackage(packageName);
        if (intent == null) say(label + " फोन में इंस्टॉल नहीं है");
        else {
            say(label + " खोल रहा हूँ");
            open(intent);
        }
    }

    private void open(Intent intent) {
        if (intent == null) {
            say("यह ऐप उपलब्ध नहीं है");
            return;
        }
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            say("ऐप खोलने में समस्या आई");
        }
    }

    private void showApps() {
        PackageManager pm = getPackageManager();
        ArrayList<ApplicationInfo> apps = new ArrayList<>();
        for (ApplicationInfo app : pm.getInstalledApplications(PackageManager.GET_META_DATA)) {
            if (!app.packageName.equals(getPackageName())
                    && pm.getLaunchIntentForPackage(app.packageName) != null) apps.add(app);
        }
        apps.sort((a, b) -> pm.getApplicationLabel(a).toString()
                .compareToIgnoreCase(pm.getApplicationLabel(b).toString()));
        String[] labels = new String[apps.size()];
        for (int i = 0; i < apps.size(); i++) labels[i] = pm.getApplicationLabel(apps.get(i)).toString();
        new android.app.AlertDialog.Builder(this)
                .setTitle("आपके फोन के Apps")
                .setItems(labels, (dialog, which) -> open(pm.getLaunchIntentForPackage(apps.get(which).packageName)))
                .setNegativeButton("बंद", null)
                .show();
    }

    private void say(String message) {
        if (voice != null && ttsReady) {
            voice.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis-" + System.currentTimeMillis());
        }
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED && !muted) {
            if (speech == null) beginListening();
            else queueRestart();
        }
    }

    @Override protected void onPause() {
        resumed = false;
        main.removeCallbacks(restart);
        if (speech != null) {
            try { speech.cancel(); } catch (Exception ignored) { }
        }
        super.onPause();
    }

    @Override protected void onDestroy() {
        destroyed = true;
        main.removeCallbacksAndMessages(null);
        stopIdleMotion();
        if (haloPulse != null) haloPulse.cancel();
        if (speech != null) {
            speech.destroy();
            speech = null;
        }
        if (voice != null) {
            voice.stop();
            voice.shutdown();
            voice = null;
        }
        super.onDestroy();
    }
}
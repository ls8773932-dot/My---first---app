package com.jarvis.puppy;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Movie;
import android.graphics.Paint;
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
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Locale;

public final class MainActivity extends Activity implements TextToSpeech.OnInitListener {
    private static final int MIC_REQUEST=41;
    private final Handler main=new Handler(Looper.getMainLooper());
    private SpeechRecognizer speech;
    private TextToSpeech voice;
    private TextView state,transcript,micStatus;
    private View halo;
    private boolean destroyed,ttsReady,resumed,muted;
    private int retryMs=1000;

    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private GradientDrawable shape(int color,int stroke,float radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));
        if(stroke!=0)d.setStroke(dp(1),stroke);return d;
    }
    private TextView text(String value,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);t.setGravity(Gravity.CENTER);
        t.setTypeface(Typeface.create("sans-serif-"+(bold?"medium":"regular"),Typeface.NORMAL));return t;
    }
    private void addAction(LinearLayout row,String label,Runnable run){
        TextView b=text(label,11,0xFFE5F1FF,true);b.setPadding(dp(7),dp(13),dp(7),dp(13));
        b.setBackground(shape(0xFF10243B,0xFF315779,13));b.setClickable(true);b.setFocusable(true);b.setOnClickListener(v->run.run());
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1f);p.setMargins(dp(3),0,dp(3),0);row.addView(b,p);
    }

    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(5894|1024|512);getWindow().setNavigationBarColor(0xFF050914);
        buildScreen();voice=new TextToSpeech(this,this);
        if(!SpeechRecognizer.isRecognitionAvailable(this))state.setText("फोन में Speech Recognition सेवा उपलब्ध नहीं है");
        else if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)beginListening();
        else requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},MIC_REQUEST);
    }

    private void buildScreen(){
        FrameLayout root=new FrameLayout(this);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xFF030812,0xFF0A1A2D,0xFF050A14}));
        LinearLayout page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setPadding(dp(22),dp(24),dp(22),dp(18));root.addView(page,new FrameLayout.LayoutParams(-1,-1));
        TextView brand=text("J A R V I S",22,0xFFF2F7FF,true);brand.setLetterSpacing(.24f);page.addView(brand);
        TextView sub=text("PERSONAL AI  •  VOICE INTERFACE",9,0xFF7FA6CE,true);sub.setLetterSpacing(.16f);
        LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,-2);sp.topMargin=dp(5);page.addView(sub,sp);

        FrameLayout stage=new FrameLayout(this);LinearLayout.LayoutParams stageP=new LinearLayout.LayoutParams(-1,0,1f);
        stageP.topMargin=dp(6);stageP.bottomMargin=dp(2);page.addView(stage,stageP);
        halo=new View(this);GradientDrawable glow=new GradientDrawable();glow.setShape(GradientDrawable.OVAL);
        glow.setColor(0x223A9CEB);glow.setStroke(dp(1),0x443B9BE0);halo.setBackground(glow);
        stage.addView(halo,new FrameLayout.LayoutParams(dp(286),dp(286),Gravity.CENTER));
        PuppyGifView puppy=new PuppyGifView();stage.addView(puppy,new FrameLayout.LayoutParams(dp(320),dp(320),Gravity.CENTER));
        ValueAnimator pulse=ValueAnimator.ofFloat(0f,1f);pulse.setDuration(2400);pulse.setRepeatCount(ValueAnimator.INFINITE);pulse.setRepeatMode(ValueAnimator.REVERSE);
        pulse.addUpdateListener(a->{float v=(float)a.getAnimatedValue();halo.setAlpha(.55f+.35f*v);halo.setScaleX(1f+.08f*v);halo.setScaleY(1f+.08f*v);});pulse.start();

        state=text("JARVIS तैयार हो रहा है…",16,0xFFF3F7FF,true);page.addView(state);
        transcript=text("“नमस्ते JARVIS” बोलें",12,0xFF91AFCF,false);
        LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-1,-2);tp.topMargin=dp(7);tp.bottomMargin=dp(12);page.addView(transcript,tp);
        LinearLayout mic=new LinearLayout(this);mic.setGravity(Gravity.CENTER);mic.setPadding(dp(12),dp(10),dp(12),dp(10));
        mic.setBackground(shape(0x332A79B8,0x664CA8ED,16));micStatus=text("◉   VOICE LISTENING   •   हिंदी",10,0xFFB9DFFF,true);
        mic.addView(micStatus);page.addView(mic,new LinearLayout.LayoutParams(-1,-2));
        TextView micToggle=text("MICROPHONE ON / OFF",10,0xFF9BC9F2,true);micToggle.setPadding(dp(14),dp(10),dp(14),dp(10));micToggle.setBackground(shape(0xFF0B1728,0xFF315779,12));LinearLayout.LayoutParams mtp=new LinearLayout.LayoutParams(-1,-2);mtp.topMargin=dp(8);page.addView(micToggle,mtp);micToggle.setOnClickListener(v->{muted=!muted;if(muted){main.removeCallbacks(restart);if(speech!=null)speech.cancel();micStatus.setText("◉   MICROPHONE OFF");state.setText("माइक्रोफोन बंद है");micToggle.setText("MICROPHONE चालू करें");}else{micToggle.setText("MICROPHONE ON / OFF");beginListening();}});

        LinearLayout row1=new LinearLayout(this);row1.setGravity(Gravity.CENTER);LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);
        rp.topMargin=dp(12);page.addView(row1,rp);
        addAction(row1,"📷 PHOTO",()->openCamera());
        addAction(row1,"🎥 CAMERA",()->openCamera());
        LinearLayout row2=new LinearLayout(this);row2.setGravity(Gravity.CENTER);LinearLayout.LayoutParams r2p=new LinearLayout.LayoutParams(-1,-2);
        r2p.topMargin=dp(8);page.addView(row2,r2p);
        addAction(row2,"▶ YOUTUBE",()->openApp("com.google.android.youtube","YouTube"));
        addAction(row2,"◎ INSTAGRAM",()->openApp("com.instagram.android","Instagram"));
        addAction(row2,"f FACEBOOK",()->openApp("com.facebook.katana","Facebook"));
        TextView foot=text("JARVIS  /  PERSONAL DEVICE ASSISTANT",8,0xFF58799B,false);
        LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(-1,-2);fp.topMargin=dp(12);page.addView(foot,fp);
        setContentView(root);
    }

    private final class PuppyGifView extends View{
        private Movie movie;private final Paint paint=new Paint(3);private final long started;
        PuppyGifView(){super(MainActivity.this);setLayerType(View.LAYER_TYPE_SOFTWARE,null);
            try(InputStream in=getAssets().open("puppy.gif")){movie=Movie.decodeStream(in);}catch(Exception ignored){}
            started=android.os.SystemClock.uptimeMillis();}
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);if(movie==null)return;int dur=movie.duration();if(dur<=0)dur=1800;
            movie.setTime((int)((android.os.SystemClock.uptimeMillis()-started)%dur));
            float scale=Math.min((getWidth()*.96f)/movie.width(),(getHeight()*.96f)/movie.height());
            float x=(getWidth()-movie.width()*scale)/2f,y=(getHeight()-movie.height()*scale)/2f;
            canvas.save();canvas.translate(x,y);canvas.scale(scale,scale);movie.draw(canvas,0,0,paint);canvas.restore();postInvalidateOnAnimation();
        }
    }

    @Override public void onInit(int result){
        if(result==TextToSpeech.SUCCESS&&voice!=null){int l=voice.setLanguage(new Locale("hi","IN"));voice.setSpeechRate(.94f);
            ttsReady=l!=TextToSpeech.LANG_MISSING_DATA&&l!=TextToSpeech.LANG_NOT_SUPPORTED;
            if(!ttsReady)state.setText("फोन में Hindi Text-to-Speech voice डाउनलोड करें");}
    }
    @Override public void onRequestPermissionsResult(int request,String[] p,int[] grants){
        super.onRequestPermissionsResult(request,p,grants);
        if(request==MIC_REQUEST&&grants.length>0&&grants[0]==PackageManager.PERMISSION_GRANTED)beginListening();
        else if(request==MIC_REQUEST)state.setText("माइक्रोफ़ोन permission दें");
    }
    private void beginListening(){
        if(destroyed||isFinishing())return;if(!SpeechRecognizer.isRecognitionAvailable(this)){state.setText("Speech Recognition उपलब्ध नहीं");return;}
        if(speech==null)speech=SpeechRecognizer.createSpeechRecognizer(this);
        speech.setRecognitionListener(new RecognitionListener(){
            @Override public void onReadyForSpeech(Bundle b){retryMs=1000;state.setText("मैं सुन रहा हूँ");micStatus.setText("◉   MICROPHONE ACTIVE   •   हिंदी");}
            @Override public void onBeginningOfSpeech(){state.setText("सुन रहा हूँ…");}
            @Override public void onRmsChanged(float rms){if(halo!=null)halo.setAlpha(Math.min(.98f,.55f+Math.max(0,rms)/35f));}
            @Override public void onBufferReceived(byte[] b){}
            @Override public void onEndOfSpeech(){state.setText("कमांड समझ रहा हूँ…");}
            @Override public void onError(int e){queueRestart();}
            @Override public void onResults(Bundle b){ArrayList<String>a=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                String s=a==null||a.isEmpty()?"":a.get(0);if(!s.isEmpty()){transcript.setText("“"+s+"”");command(s.toLowerCase(new Locale("hi","IN")));}queueRestart();}
            @Override public void onPartialResults(Bundle b){}
            @Override public void onEvent(int e,Bundle b){}
        });listen();
    }
    private void listen(){
        if(destroyed||isFinishing()||!resumed||muted||checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)return;
        Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"hi-IN");i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,"hi-IN");i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,3);
        try{speech.startListening(i);}catch(RuntimeException e){queueRestart();}
    }
    private void queueRestart(){main.removeCallbacks(restart);if(destroyed||!resumed||muted)return;main.postDelayed(restart,retryMs);retryMs=Math.min(6000,retryMs*2);}
    private final Runnable restart=()->{if(!destroyed)listen();};
    private boolean has(String s,String...words){for(String w:words)if(s.contains(w))return true;return false;}
    private void command(String s){
        if(has(s,"नमस्ते","हेलो","hello","जार्विस")){say("जी, बताइए। मैं सुन रहा हूँ।");state.setText("आपकी मदद के लिए तैयार");return;}
        if(has(s,"कैमरा","camera","फोटो","तस्वीर")){say("JARVIS कैमरा खोल रहा हूँ");openCamera();return;}
        if(has(s,"वीडियो","video","रिकॉर्ड")){say("JARVIS वीडियो कैमरा खोल रहा हूँ");openCamera();return;}
        if(has(s,"इंस्टाग्राम","instagram")){openApp("com.instagram.android","Instagram");return;}
        if(has(s,"यूट्यूब","youtube")){openApp("com.google.android.youtube","YouTube");return;}
        if(has(s,"फेसबुक","facebook")){openApp("com.facebook.katana","Facebook");return;}
        String pkg=findApp(s);if(pkg!=null){say("ऐप खोल रहा हूँ");open(getPackageManager().getLaunchIntentForPackage(pkg));}
        else{say("माफ़ कीजिए, यह कमांड समझ नहीं आया");state.setText("कमांड दोबारा बोलें");}
    }
    private String findApp(String spoken){PackageManager pm=getPackageManager();for(ApplicationInfo app:pm.getInstalledApplications(PackageManager.GET_META_DATA)){
        if(app.packageName.equals(getPackageName()))continue;String label=pm.getApplicationLabel(app).toString().toLowerCase(new Locale("hi","IN"));
        if(label.length()>2&&(spoken.contains(label)||label.contains(spoken)))return app.packageName;}return null;}
    private void openCamera(){try{startActivity(new Intent(this,CameraActivity.class));}catch(Exception e){say("कैमरा खोलने में समस्या आई");}}
    private void openApp(String pkg,String label){Intent i=getPackageManager().getLaunchIntentForPackage(pkg);if(i==null)say(label+" फोन में इंस्टॉल नहीं है");else{say(label+" खोल रहा हूँ");open(i);}}
    private void open(Intent i){if(i==null){say("यह ऐप उपलब्ध नहीं है");return;}try{i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);startActivity(i);}catch(Exception e){say("ऐप खोलने में समस्या आई");}}
    private void say(String s){if(voice!=null&&ttsReady)voice.speak(s,TextToSpeech.QUEUE_FLUSH,null,"jarvis-"+System.currentTimeMillis());}
    @Override protected void onResume(){super.onResume();resumed=true;if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED){if(speech==null)beginListening();else queueRestart();}}
    @Override protected void onPause(){resumed=false;main.removeCallbacks(restart);if(speech!=null){try{speech.cancel();}catch(Exception ignored){}}super.onPause();}
    @Override protected void onDestroy(){destroyed=true;main.removeCallbacksAndMessages(null);if(speech!=null){speech.destroy();speech=null;}
        if(voice!=null){voice.stop();voice.shutdown();voice=null;}super.onDestroy();}
}
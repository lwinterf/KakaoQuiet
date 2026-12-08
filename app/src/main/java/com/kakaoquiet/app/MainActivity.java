package com.kakaoquiet.app;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import org.json.*;
import java.text.DateFormat;
import java.util.Date;

public class MainActivity extends Activity {
    private LinearLayout root, history;
    private TextView status;
    private UpdateUi updates;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable refresh=new Runnable(){public void run(){update();handler.postDelayed(this,3000);}};
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private SharedPreferences p(){return Store.prefs(this);}
    private TextView label(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(Color.rgb(230,233,238));t.setPadding(0,dp(6),0,dp(6));return t;}
    private void heading(String s){root.addView(label(s,21));}
    private void button(String s,Runnable action){Button b=new Button(this);b.setText(s);b.setAllCaps(false);root.addView(b);b.setOnClickListener(v->action.run());}
    private Switch toggle(String name,String key){Switch s=new Switch(this);s.setText(name);s.setChecked(p().getBoolean(key,false));root.addView(s);s.setOnCheckedChangeListener((v,on)->{p().edit().putBoolean(key,on).apply();update();});return s;}
    private EditText field(String hint,String key,boolean secret){EditText e=new EditText(this);e.setHint(hint);e.setText(p().getString(key,""));e.setSingleLine(true);if(secret)e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);root.addView(e);return e;}
    @Override public void onCreate(Bundle b){super.onCreate(b);Notify.channels(this);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        if(p().contains("url")||p().contains("token"))p().edit().remove("url").remove("token").putBoolean("ai",false).commit();
        ScrollView scroll=new ScrollView(this);root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(20),dp(24),dp(20),dp(32));root.setBackgroundColor(Color.rgb(20,23,30));scroll.addView(root);setContentView(scroll);
        heading("카톡 쉼표 v0.3");root.addView(label("카톡을 열지 않아도, 필요한 메시지는 놓치지 않도록.",15));status=label("",14);root.addView(status);
        button("1. 알림 접근 권한 설정",()->startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        button("2. 쉼표 알림 허용",()->{if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},1);else startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));});
        button("테스트 알림 보내기",()->{boolean ok=Notify.send(this,"test","테스트","내일까지 서류를 제출해 주세요.",Classifier.Level.IMPORTANT);Toast.makeText(this,ok?"테스트 알림 전송":"알림 권한을 확인하세요",Toast.LENGTH_LONG).show();});
        toggle("카카오톡 알림 분석 시작","enabled");toggle("분석 후 원본 카톡 알림 자동 제거 (테스트 후 켜기)","hide");
        root.addView(label("카카오톡 알림은 허용하되 무음·팝업 끄기·잠금화면 숨기기로 설정하세요. 보이스톡, 내용이 없는 알림, 오류가 난 알림은 제거하지 않습니다.",14));
        heading("중요도 설정");EditText vip=field("중요 인물/채팅방 이름 (쉼표로 구분)","vip",false);EditText words=field("추가 중요 키워드 (쉼표로 구분)","words",false);
        heading("광고 / 제외 키워드");
        EditText blocks=field("제외 키워드 (쉼표로 구분)","blocks",false);
        blocks.setText(p().getString("blocks",Classifier.DEFAULT_BLOCKS));
        root.addView(label("제외 키워드가 포함된 메시지는 AI에 전송하지 않고 기록만 남깁니다. 원본 제거 옵션이 켜져 있을 때 카톡 알림도 제거합니다. 여러 메시지가 묶인 경우 모두 일치할 때만 제외합니다. 비워 두면 제외 기능을 사용하지 않습니다.",14));
        button("제외 키워드 저장",()->{boolean ok=p().edit().putString("blocks",blocks.getText().toString()).commit();Toast.makeText(this,ok?"제외 키워드 저장 완료":"저장 실패",Toast.LENGTH_SHORT).show();});
        heading("선택: OpenAI 직접 연동");root.addView(label("서버 없이 OpenAI에 직접 연결합니다. AI를 켜면 확인 필요 알림의 제목과 본문이 OpenAI로 전송됩니다. API 키는 Android Keystore 기반 AES-GCM으로 암호화합니다. 개인용으로만 사용하고 키 유출에 주의하세요.",14));
        TextView keyStatus=label(KeyVault.has(this)?"API 키 저장됨":"API 키 미등록",14);root.addView(keyStatus);
        EditText apiKey=new EditText(this);apiKey.setHint("OpenAI API 키 (sk-...)");apiKey.setSingleLine(true);apiKey.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);apiKey.setSaveEnabled(false);if(Build.VERSION.SDK_INT>=26)apiKey.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);root.addView(apiKey);
        EditText model=field("모델 ID", "model",false);if(model.getText().length()==0)model.setText(Ai.DEFAULT_MODEL);
        Switch ai=new Switch(this);ai.setText("AI 보조 분류 사용 (저장 후 적용)");ai.setChecked(p().getBoolean("ai",false)&&KeyVault.has(this));root.addView(ai);
        root.addView(label("일일 최대 100회 API 요청(연결 테스트 포함). AI는 확인 필요 메시지만 분석하며, 오류가 나면 원본을 유지합니다.",14));
        button("설정 저장",()->{String m=model.getText().toString().trim(),k=apiKey.getText().toString().trim();
            if(!m.matches("[A-Za-z0-9._:-]{1,128}")){Toast.makeText(this,"모델 ID를 확인하세요.",Toast.LENGTH_LONG).show();return;}
            if(!k.isEmpty()&&(!k.startsWith("sk-")||k.length()<12||k.matches(".*\\s.*"))){Toast.makeText(this,"API 키 형식을 확인하세요.",Toast.LENGTH_LONG).show();return;}
            try{if(!k.isEmpty()){KeyVault.save(this,k);apiKey.setText("");}if(ai.isChecked()&&KeyVault.read(this).isEmpty()){ai.setChecked(false);Toast.makeText(this,"API 키를 먼저 등록하세요.",Toast.LENGTH_LONG).show();return;}
                if(!p().edit().putString("vip",vip.getText().toString()).putString("words",words.getText().toString()).putString("blocks",blocks.getText().toString()).putString("model",m).putBoolean("ai",ai.isChecked()).commit())throw new IllegalStateException();
                keyStatus.setText(KeyVault.has(this)?"API 키 저장됨":"API 키 미등록");Toast.makeText(this,"설정 저장 완료",Toast.LENGTH_SHORT).show();
            }catch(Exception ignored){p().edit().putBoolean("ai",false).commit();ai.setChecked(false);Toast.makeText(this,"보안 저장 오류: AI를 사용하지 않습니다.",Toast.LENGTH_LONG).show();}});
        TextView apiStatus=label("연결 테스트는 가상의 메시지만 전송합니다.",14);root.addView(apiStatus);
        Button test=new Button(this);test.setText("API 연결 테스트 (저장한 설정 사용)");root.addView(test);test.setOnClickListener(v->{test.setEnabled(false);apiStatus.setText("연결 테스트 중");new Thread(()->{Ai.Result result=Ai.call(this,"테스트","내일까지 서류를 제출해 주세요.");runOnUiThread(()->{if(isDestroyed())return;apiStatus.setText(result.status+" · 오늘 "+Ai.used(this)+"/100회");test.setEnabled(true);});}).start();});
        button("API 키 삭제 및 AI 끄기",()->new AlertDialog.Builder(this).setMessage("저장된 API 키를 삭제할까요? OpenAI 사이트의 키 자체는 폐기되지 않습니다.").setNegativeButton("취소",null).setPositiveButton("삭제",(d,w)->{try{KeyVault.clear(this);ai.setChecked(false);apiKey.setText("");keyStatus.setText("API 키 미등록");}catch(Exception ignored){p().edit().putBoolean("ai",false).commit();ai.setChecked(false);Toast.makeText(this,"키 삭제 상태를 확인하세요.",Toast.LENGTH_LONG).show();}}).show());
        heading("앱 업데이트");updates=new UpdateUi(this,root);
        heading("수신 기록 · 최근 300건");root.addView(label("조용히 보관된 메시지와 확인 필요 메시지도 여기에 표시합니다.",14));
        button("기록 전체 삭제",()->new AlertDialog.Builder(this).setMessage("이 앱에 저장한 기록을 모두 지울까요? 카카오톡 대화 자체는 삭제되지 않습니다.").setNegativeButton("취소",null).setPositiveButton("삭제",(d,w)->{Store.clear(this);update();}).show());
        history=new LinearLayout(this);history.setOrientation(LinearLayout.VERTICAL);root.addView(history);update();
    }
    private String lastHistory="";
    private void update(){if(status==null)return;status.setText("알림 수집: "+(KakaoListener.connected?"연결됨":"연결 안 됨")+"   ·   재알림: "+(Notify.ready(this)?"허용됨":"권한 확인 필요")+"\n분석: "+(p().getBoolean("enabled",false)?"켜짐":"꺼짐"));if(history==null)return;JSONArray a=Store.history(this);String data=a.toString();if(data.equals(lastHistory))return;lastHistory=data;history.removeAllViews();if(a.length()==0)history.addView(label("아직 수집된 메시지가 없습니다.",14));for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o==null)continue;String level=o.optString("level");String name=level.equals("URGENT")?"긴급":level.equals("IMPORTANT")?"중요":level.equals("QUIET")?"조용히 보관":level.equals("BLOCKED")?"제외됨":"확인 필요";TextView t=label(name+" · "+o.optString("title")+"\n"+o.optString("body")+"\n"+DateFormat.getDateTimeInstance().format(new Date(o.optLong("time"))),14);history.addView(t);View line=new View(this);line.setBackgroundColor(Color.DKGRAY);history.addView(line,new LinearLayout.LayoutParams(-1,dp(1)));}}
    @Override protected void onResume(){super.onResume();handler.removeCallbacks(refresh);handler.post(refresh);if(updates!=null)updates.onResume();}
    @Override protected void onPause(){handler.removeCallbacks(refresh);super.onPause();}
}

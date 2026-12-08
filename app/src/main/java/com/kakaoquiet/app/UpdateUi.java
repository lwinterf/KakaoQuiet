package com.kakaoquiet.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.ClipData;
import android.net.Uri;
import android.provider.Settings;
import android.widget.*;
import java.io.File;

final class UpdateUi {
    private final Activity activity;
    private final EditText repo;
    private final TextView status;
    private final Button check,download;
    private Updates.Release available;
    private File pending;
    private boolean busy,autoChecked;
    UpdateUi(Activity activity,LinearLayout root){
        this.activity=activity;
        status=new TextView(activity);status.setText("현재 v0.3.0 · 공개 GitHub 릴리스 저장소를 최초 1회 입력하세요.");root.addView(status);
        repo=new EditText(activity);repo.setSingleLine(true);repo.setHint("GitHub owner/repo");repo.setText(Store.prefs(activity).getString("update_repo",""));root.addView(repo);
        check=new Button(activity);check.setText("저장소 저장 / 업데이트 확인");root.addView(check);check.setOnClickListener(v->check(true));
        download=new Button(activity);download.setText("새 버전 다운로드 및 설치");download.setEnabled(false);root.addView(download);download.setOnClickListener(v->{if(pending!=null)install();else if(available!=null)new AlertDialog.Builder(activity).setMessage(available.tag+" APK를 다운로드할까요? 기존 앱과 패키지 및 서명을 검사한 후 설치 승인을 요청합니다.").setNegativeButton("취소",null).setPositiveButton("다운로드",(d,w)->fetch()).show();});
        TextView note=new TextView(activity);note.setText("앱을 열 때 새 버전을 자동 확인합니다. 설치에는 사용자 승인이 필요합니다. 공개 저장소에 APK 하나를 포함한 정식 릴리스가 필요합니다.");root.addView(note);
    }
    void onResume(){if(!autoChecked){autoChecked=true;if(UpdateRules.validRepo(Store.prefs(activity).getString("update_repo","")))check(false);}}
    private void setBusy(boolean b){busy=b;check.setEnabled(!b);repo.setEnabled(!b);download.setEnabled(!b&&(available!=null||pending!=null));}
    private void check(boolean save){
        if(busy)return;String r=repo.getText().toString().trim();
        if(!UpdateRules.validRepo(r)){status.setText("GitHub 저장소를 owner/repo 형식으로 입력하세요.");return;}
        if(save&&!Store.prefs(activity).edit().putString("update_repo",r).commit()){status.setText("저장소 설정 저장 실패");return;}
        pending=null;available=null;setBusy(true);status.setText("업데이트 확인 중...");
        new Thread(()->{try{Updates.Release release=Updates.latest(activity,r);activity.runOnUiThread(()->{if(activity.isDestroyed())return;available=release;status.setText(release==null?"현재 최신 버전입니다.":"새 버전 "+release.tag+" 사용 가능");setBusy(false);});}catch(Exception e){failure(e);}}).start();
    }
    private void fetch(){if(busy||available==null)return;Updates.Release release=available;setBusy(true);status.setText("APK 다운로드 및 서명 검사 중...");new Thread(()->{try{File f=Updates.download(activity,release);activity.runOnUiThread(()->{if(activity.isDestroyed())return;pending=f;status.setText("패키지·버전·서명 확인 완료. 설치를 승인하세요.");setBusy(false);install();});}catch(Exception e){failure(e);}}).start();}
    private void failure(Exception e){activity.runOnUiThread(()->{if(activity.isDestroyed())return;String message=e.getMessage();status.setText("업데이트 실패: "+(message==null?"연결 또는 파일 오류":message));setBusy(false);});}
    private void install(){
        if(pending==null||available==null)return;
        try{
            Updates.verify(activity,pending,available.tag);
            if(!activity.getPackageManager().canRequestPackageInstalls()){
                new AlertDialog.Builder(activity).setMessage("설치를 진행하려면 안드로이드의 이 앱에서 설치 허용이 필요합니다. 기기 보안 정책이 설치를 차단하면 진행하지 마세요. 허용 후 다운로드 및 설치 버튼을 다시 누르세요.").setNegativeButton("취소",null).setPositiveButton("설정 열기",(d,w)->{try{activity.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+activity.getPackageName())));}catch(Exception e){failure(e);}}).show();return;
            }
            Uri uri=Uri.parse("content://"+activity.getPackageName()+".updates/"+pending.getName());
            Intent intent=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);intent.setClipData(ClipData.newRawUri("APK",uri));activity.startActivity(intent);
        }catch(Exception e){failure(e);}
    }
}

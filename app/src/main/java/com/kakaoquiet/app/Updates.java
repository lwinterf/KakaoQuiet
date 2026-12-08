package com.kakaoquiet.app;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import java.io.*;
import java.net.URL;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

final class Updates {
    private static final long MAX_APK=100L*1024*1024;
    static final class Release {
        final String tag,url; final long size;
        Release(String tag,String url,long size){this.tag=tag;this.url=url;this.size=size;}
    }
    private static HttpsURLConnection connect(String raw, boolean asset) throws IOException {
        URL u=new URL(raw);
        for(int i=0;i<6;i++){
            String host=u.getHost().toLowerCase(Locale.ROOT);
            boolean allowed=asset ? (host.equals("github.com")||host.equals("release-assets.githubusercontent.com")||host.equals("objects.githubusercontent.com")) : host.equals("api.github.com");
            if(!"https".equals(u.getProtocol())||!allowed||u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443))throw new IOException("허용되지 않은 다운로드 주소");
            HttpsURLConnection c=(HttpsURLConnection)u.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(20000);c.setRequestProperty("User-Agent","KakaoQuiet-Updater/0.3");if(!asset)c.setRequestProperty("Accept","application/vnd.github+json");
            int code;try{code=c.getResponseCode();}catch(IOException e){c.disconnect();throw e;}
            if(code==301||code==302||code==303||code==307||code==308){String next=c.getHeaderField("Location");c.disconnect();if(next==null)throw new IOException("잘못된 이동 주소");u=new URL(u,next);continue;}
            if(code!=200){c.disconnect();throw new IOException("GitHub HTTP "+code);}
            return c;
        }
        throw new IOException("다운로드 주소 이동 횟수 초과");
    }
    static Release latest(Context ctx,String repo) throws Exception {
        if(!UpdateRules.validRepo(repo))throw new IOException("저장소 형식: owner/repo");
        HttpsURLConnection c=connect("https://api.github.com/repos/"+repo+"/releases/latest",false);
        JSONObject j;
        try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>1024*1024)throw new IOException("릴리스 정보 크기 초과");out.write(buf,0,n);}j=new JSONObject(out.toString("UTF-8"));
        }finally{c.disconnect();}
        if(j.optBoolean("draft")||j.optBoolean("prerelease"))throw new IOException("정식 릴리스가 아닙니다");
        String tag=j.optString("tag_name");String local=ctx.getPackageManager().getPackageInfo(ctx.getPackageName(),0).versionName;
        if(UpdateRules.compareVersions(tag,local)<=0)return null;
        JSONArray assets=j.optJSONArray("assets");Release result=null;
        if(assets!=null)for(int i=0;i<assets.length();i++){
            JSONObject a=assets.optJSONObject(i);if(a==null)continue;
            String name=a.optString("name"),url=a.optString("browser_download_url");long size=a.optLong("size");
            if(!name.toLowerCase(Locale.ROOT).endsWith(".apk")||size<=0||size>MAX_APK)continue;
            URL u=new URL(url);if(!"https".equals(u.getProtocol())||!"github.com".equalsIgnoreCase(u.getHost())||!u.getPath().toLowerCase(Locale.ROOT).startsWith(("/"+repo+"/releases/download/").toLowerCase(Locale.ROOT)))continue;
            if(result!=null)throw new IOException("릴리스에는 APK 하나만 등록하세요");result=new Release(tag,url,size);
        }
        if(result==null)throw new IOException("릴리스에 설치용 APK가 없습니다");return result;
    }
    static File download(Context ctx,Release release)throws Exception{
        File dir=new File(ctx.getCacheDir(),"updates");if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("저장 공간 오류");
        File file=new File(dir,UUID.randomUUID().toString()+".apk");boolean ok=false;
        HttpsURLConnection c=connect(release.url,true);
        try{
            long total=0;try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(file)){
                byte[] buf=new byte[32768];int n;while((n=in.read(buf))!=-1){total+=n;if(total>MAX_APK||total>release.size)throw new IOException("APK 크기 초과");out.write(buf,0,n);}
            }
            if(total!=release.size)throw new IOException("APK 다운로드가 완전하지 않습니다");verify(ctx,file,release.tag);ok=true;return file;
        }finally{c.disconnect();if(!ok)file.delete();}
    }
    private static Set<Signature> signatures(PackageInfo p){
        Signature[] a=Build.VERSION.SDK_INT>=28?(p.signingInfo==null?null:p.signingInfo.getApkContentsSigners()):p.signatures;
        return a==null?Collections.emptySet():new HashSet<>(Arrays.asList(a));
    }
    static void verify(Context ctx,File f,String tag)throws Exception{
        PackageManager pm=ctx.getPackageManager();int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
        PackageInfo old=pm.getPackageInfo(ctx.getPackageName(),flags),next=pm.getPackageArchiveInfo(f.getAbsolutePath(),flags);
        if(next==null||!ctx.getPackageName().equals(next.packageName))throw new IOException("앱 패키지가 일치하지 않습니다");
        long before=Build.VERSION.SDK_INT>=28?old.getLongVersionCode():old.versionCode,after=Build.VERSION.SDK_INT>=28?next.getLongVersionCode():next.versionCode;
        if(after<=before||UpdateRules.compareVersions(next.versionName,tag)!=0)throw new IOException("APK 버전과 릴리스 태그를 확인하세요");
        Set<Signature> a=signatures(old),b=signatures(next);if(a.isEmpty()||!a.equals(b))throw new IOException("기존 앱과 APK 서명이 다릅니다. 설치하지 않습니다.");
    }
    private Updates(){}
}

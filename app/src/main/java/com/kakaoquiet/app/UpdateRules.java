package com.kakaoquiet.app;

import java.io.IOException;

public final class UpdateRules {
    public static boolean validRepo(String repo){return repo.matches("[A-Za-z0-9][A-Za-z0-9-]{0,38}/[A-Za-z0-9_.-]{1,100}")&&!repo.endsWith("/.")&&!repo.endsWith("/..");}
    public static int compareVersions(String a,String b) throws IOException {
        if(a==null||b==null||!a.matches("v?[0-9]{1,6}\\.[0-9]{1,6}\\.[0-9]{1,6}")||!b.matches("v?[0-9]{1,6}\\.[0-9]{1,6}\\.[0-9]{1,6}"))throw new IOException("릴리스 태그는 v0.4.0 형태여야 합니다");
        String[] x=a.replaceFirst("^v","").split("\\."),y=b.replaceFirst("^v","").split("\\.");for(int i=0;i<3;i++){int cmp=Integer.compare(Integer.parseInt(x[i]),Integer.parseInt(y[i]));if(cmp!=0)return cmp;}return 0;
    }
    private UpdateRules(){}
}

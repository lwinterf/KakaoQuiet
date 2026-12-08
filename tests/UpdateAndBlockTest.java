package com.kakaoquiet.app;

import com.kakaoquiet.app.Classifier;
import com.kakaoquiet.app.UpdateRules;
import java.util.Arrays;
import static com.kakaoquiet.app.Classifier.Level.*;
public class UpdateAndBlockTest {
    static int count=0;
    static void check(boolean ok){if(!ok)throw new AssertionError("test "+(count+1));count++;}
    public static void main(String[] args)throws Exception{
        String d=Classifier.DEFAULT_BLOCKS;
        check(Classifier.classify("쇼핑몰","(광고) 오늘까지 쿠폰\n할인 행사","쇼핑몰","쿠폰",d)==BLOCKED);
        check(Classifier.classify("쇼핑몰","[광고] 쿠폰","","",d)==BLOCKED);
        check(Classifier.classify("쇼핑몰","(ad) coupon","","",d)==BLOCKED);
        check(Classifier.classify("친구","(광고) 쿠폰","","","")!=BLOCKED);
        check(Classifier.classify("친구","내일까지 서류 제출","","",d)==IMPORTANT);
        check(Classifier.classify("친구","(스팸) 할인","","","(스팸)")==BLOCKED);
        check(!Classifier.allBlocked(Arrays.asList("(광고) 할인","응급실에 갔어"),d));
        check(Classifier.allBlocked(Arrays.asList("(광고) 할인\n오늘까지","[광고] 쿠폰"),d));
        check(!Classifier.allBlocked(Arrays.asList(""),d));
        check(!Classifier.blocked("광고 문의",d));
        check(UpdateRules.validRepo("my-user/KakaoQuiet"));
        check(!UpdateRules.validRepo("https://github.com/my-user/KakaoQuiet"));
        check(!UpdateRules.validRepo("owner/.."));
        check(!UpdateRules.validRepo("owner/repo?secret=abc"));
        check(UpdateRules.compareVersions("v0.10.0","0.3.0")>0);
        check(UpdateRules.compareVersions("v0.3.0","0.3.0")==0);
        check(UpdateRules.compareVersions("0.2.9","v0.3.0")<0);
        try{UpdateRules.compareVersions("v0.4.0-beta","0.3.0");throw new AssertionError();}catch(java.io.IOException expected){count++;}
        System.out.println(count+" block/update rule tests passed");
    }
}

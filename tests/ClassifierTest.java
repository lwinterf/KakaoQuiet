package com.kakaoquiet.app;

import com.kakaoquiet.app.Classifier;
import static com.kakaoquiet.app.Classifier.Level.*;
public class ClassifierTest {
    static void check(String title,String body,String vip,String words,Classifier.Level expected){Classifier.Level actual=Classifier.classify(title,body,vip,words);if(actual!=expected)throw new AssertionError(actual+" != "+expected);}
    public static void main(String[] args){check("친구","응급실에 갔어","","",URGENT);check("팀장","내일까지 서류 제출","","",IMPORTANT);check("엄마","ㅎㅎ","엄마","",IMPORTANT);check("친구","ㅋㅋㅋㅋ","","",QUIET);check("친구","일이 생겼어","","",REVIEW);check("친구","프로젝트 알파","","알파",IMPORTANT);check("친구","뭐해?","","",IMPORTANT);check("친구","ㅋㅋ\n사고 났어","","",URGENT);System.out.println("8 classifier tests passed");}
}

package com.kakaoquiet.app;

import java.util.Locale;

public final class Classifier {
    public enum Level { URGENT, IMPORTANT, REVIEW, QUIET, BLOCKED }
    private static boolean contains(String text, String words) {
        for (String word : words.split("[,\\n]")) {
            word = word.trim().toLowerCase(Locale.ROOT);
            if (!word.isEmpty() && text.contains(word)) return true;
        }
        return false;
    }
    public static final String DEFAULT_BLOCKS = "(광고),[광고],(AD)";
    public static boolean blocked(String body, String words) {
        return body != null && words != null && contains(body.toLowerCase(Locale.ROOT), words);
    }
    public static boolean allBlocked(java.util.List<String> messages, String words) {
        if (messages.isEmpty()) return false;
        for (String message : messages) if (!blocked(message, words)) return false;
        return true;
    }
    public static Level classify(String title, String body, String vip, String custom, String blocks) {
        return blocked(body, blocks) ? Level.BLOCKED : classify(title, body, vip, custom);
    }
    public static Level classify(String title, String body, String vip, String custom) {
        String t = (title + " " + body).toLowerCase(Locale.ROOT);
        if (contains(t, "응급,119,사고,위급,긴급,급해,수술,입원,병원,살려,위험,다쳤,화재,구급")) return Level.URGENT;
        if (contains(title.toLowerCase(Locale.ROOT), vip) || contains(t, custom) ||
            contains(t, "내일까지,오늘까지,마감,제출,회의,일정,약속,변경,취소,연락해,전화해,답장,확인해,결제,입금,송금,보안,인증,비밀번호,출근,면접,부탁,가능해,언제,어디,도착") || t.contains("?") || t.contains("？")) return Level.IMPORTANT;
        // Only a very narrow exact match is quiet. Anything uncertain is delivered.
        if (body.trim().matches("[ㅋㅎㅠㅜ]{2,}[.! ]*") || body.trim().matches("(ㅋㅋ|ㅎㅎ|ㅇㅋ|넵|감사합니다|고마워|고마워요)[.!~ ]*")) return Level.QUIET;
        return Level.REVIEW;
    }
    private Classifier() {}
}

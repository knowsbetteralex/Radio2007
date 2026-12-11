package com.radio2007;

import android.graphics.Color;

final class Skin {
    static final String[] NAMES={"Purple tears","Pink heartbreak","Black forest","Soft forest","Auto by genre"};
    final int bg,panel,accent,ink,muted,edge;
    final String mark;
    final boolean checker;
    Skin(String bg,String panel,String accent,String ink,String muted,String edge,String mark,boolean checker) {
        this.bg=Color.parseColor(bg);this.panel=Color.parseColor(panel);this.accent=Color.parseColor(accent);
        this.ink=Color.parseColor(ink);this.muted=Color.parseColor(muted);this.edge=Color.parseColor(edge);
        this.mark=mark;this.checker=checker;
    }
    static final Skin[] SKINS={
        new Skin("#100919","#241333","#CD85FF","#FAEDFF","#C4A7D4","#58306F","♡ ☠ ♡",true),
        new Skin("#190B15","#301225","#FF70C5","#FFF0F9","#E2ADC8","#773154","♡ ✦ ♡",true),
        new Skin("#090B0E","#171A1D","#C5CCD3","#F5F5F5","#A4AFBA","#41474E","☾ ✧ ☾",false),
        new Skin("#12201C","#21372C","#B8E3A7","#F3FFE9","#BDD1B8","#426853","✿ ♡ ✿",false)
    };
    static Skin pick(int choice,Station station){
        if(choice<4)return SKINS[Math.max(0,choice)];
        if(station==null)return SKINS[0];
        switch(station.genre()){
            case "Emo":return SKINS[1];
            case "Black metal":case "Metal":case "Goth":return SKINS[2];
            case "Indie":return SKINS[3];
            default:return SKINS[0];
        }
    }
}

package com.radio2007;

import androidx.media3.common.MediaMetadata;
import org.json.JSONObject;
import java.util.Locale;

final class Track {
    final String artist,title,station;
    Track(String artist,String title,String station){this.artist=artist.trim();this.title=title.trim();this.station=station;}
    static Track from(MediaMetadata m,Station s){
        if(m==null||s==null)return null;
        String t=m.title==null?"":m.title.toString().trim();
        String a=m.artist==null?"":m.artist.toString().trim();
        if(t.isEmpty()||t.equalsIgnoreCase(s.name))return null;
        if(a.equalsIgnoreCase(s.location()))a="";
        if(a.isEmpty()){
            int pos=t.indexOf(" - ");int length=3;
            if(pos<0)pos=t.indexOf(" – ");
            if(pos<0)pos=t.indexOf(" — ");
            if(pos>0&&pos+length<t.length()){a=t.substring(0,pos).trim();t=t.substring(pos+length).trim();}
        }
        return t.isEmpty()?null:new Track(a,t,s.name);
    }
    String display(){return artist.isEmpty()?title:artist+" — "+title;}
    String key(){return display().replaceAll("\\s+"," ").toLowerCase(Locale.ROOT);}
    String query(){return (artist+" "+title).trim();}
    JSONObject json(){JSONObject o=new JSONObject();try{o.put("artist",artist);o.put("title",title);o.put("station",station);}catch(Exception ignored){}return o;}
    static Track read(JSONObject o){return new Track(o.optString("artist"),o.optString("title"),o.optString("station"));}
}

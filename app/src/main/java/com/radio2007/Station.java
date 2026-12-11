package com.radio2007;

import org.json.JSONObject;
import java.util.Locale;

final class Station {
    final JSONObject data;
    final String id, name, url, country, state, tags, homepage, codec, language;
    final int bitrate, votes;
    final double lat, lon;
    final boolean hls;
    Station(JSONObject o) {
        data=o;
        id=str(o,"stationuuid"); name=str(o,"name");
        String resolved=str(o,"url_resolved");
        url=resolved.isEmpty()?str(o,"url"):resolved;
        country=str(o,"country"); state=str(o,"state"); tags=str(o,"tags");
        homepage=str(o,"homepage"); codec=str(o,"codec"); language=str(o,"language");
        bitrate=o.optInt("bitrate"); votes=o.optInt("votes");
        lat=o.optDouble("geo_lat",Double.NaN); lon=o.optDouble("geo_long",Double.NaN);
        hls=o.optInt("hls")==1;
    }
    static String str(JSONObject o,String k) { return o.isNull(k)?"":o.optString(k,"").trim(); }
    boolean valid() { return !name.isEmpty()&&!id.isEmpty()&&(url.startsWith("https://")||url.startsWith("http://")); }
    boolean hasGeo(){return Double.isFinite(lat)&&Double.isFinite(lon)&&Math.abs(lat)<=90&&Math.abs(lon)<=180;}
    String location(){return state.isEmpty()?country:country.isEmpty()?state:state+", "+country;}
    String genre() {
        String s=(name+" "+tags).toLowerCase(Locale.ROOT);
        if(s.contains("black metal")||s.contains("blackmetal")) return "Black metal";
        if(s.contains("emo")||s.contains("screamo")||s.contains("post-hardcore")||s.contains("post hardcore")) return "Emo";
        if(s.contains("metal")) return "Metal";
        if(s.contains("punk")||s.contains("hardcore")) return "Punk / hardcore";
        if(s.contains("indie")||s.contains("shoegaze")||s.contains("dream pop")) return "Indie";
        if(s.contains("goth")||s.contains("darkwave")) return "Goth";
        return "Alternative";
    }
    String details() { return String.join(" · ", java.util.Arrays.asList(
        location().isEmpty()?"—":location(),genre(),codec+(bitrate>0?" "+bitrate+" kbps":""))); }
}

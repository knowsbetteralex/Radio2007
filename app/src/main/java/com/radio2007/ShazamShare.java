package com.radio2007;

import android.text.Html;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.regex.*;

// Share payloads vary by Shazam version and language. Never invent missing fields.
final class ShazamShare {
    static final class Parsed {
        final String artist,title,link;
        Parsed(String artist,String title,String link){this.artist=artist.trim();this.title=title.trim();this.link=link;}
    }
    private static final Pattern URL=Pattern.compile("https?://[^\\s<>\"']+",Pattern.CASE_INSENSITIVE);
    private static final Pattern SONG_ID=Pattern.compile("/(?:song|track)/([0-9]+)(?:/|$)",Pattern.CASE_INSENSITIVE);
    private static final Pattern PREFIX=Pattern.compile("(?i)^(?:I just Shazamed|I Shazamed|I discovered|Listen to|Check out|Я наш[её]л(?:а)?|Я распознал(?:а)?)\\s*[:：]?\\s+");
    private static boolean hostAllowed(String host){
        return host!=null&&(host.equalsIgnoreCase("shazam.com")||host.equalsIgnoreCase("www.shazam.com")||host.equalsIgnoreCase("shz.am"));
    }
    private static String safeLink(String raw){
        Matcher m=URL.matcher(raw);
        while(m.find()){
            String value=m.group().replaceFirst("[.,;!?\\)\\]]+$","");
            try{
                URI u=new URI(value);
                if(!hostAllowed(u.getHost())||u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443))continue;
                Matcher id=SONG_ID.matcher(u.getPath()==null?"":u.getPath());
                if(id.find())return "https://www.shazam.com/song/"+id.group(1);
                if("shz.am".equalsIgnoreCase(u.getHost())&&u.getPath()!=null&&!u.getPath().equals("/"))return new URI("https",u.getHost(),u.getPath(),null).toASCIIString();
            }catch(Exception ignored){}
        }
        return "";
    }
    private static String clean(String s){
        return PREFIX.matcher(URL.matcher(s).replaceAll("").trim()).replaceFirst("").trim().replaceFirst("(?i)\\s+(?:on Shazam|в Shazam)[.!]?$","").replaceFirst("(?i)\\s*[|]\\s*Shazam\\s*$","").trim();
    }
    private static Parsed split(String text,String link){
        String s=clean(text);
        if(s.isEmpty()||s.equalsIgnoreCase("Shazam")||s.equalsIgnoreCase("I just Shazamed"))return new Parsed("","",link);
        Matcher by=Pattern.compile("(?i)^(.+?)\\s+(?:by|от)\\s+(.+?)\\s*$").matcher(s);
        if(by.matches())return new Parsed(by.group(2).replaceFirst("\\.$",""),by.group(1),link);
        String[] parts=s.split("\\s+[—–-]\\s+",2);
        // Shazam public page and standard share headings use title – artist.
        if(parts.length==2)return new Parsed(parts[1],parts[0],link);
        return new Parsed("",s,link);
    }
    static Parsed parse(String raw,String subject){
        String link=safeLink(raw+" "+subject);
        Parsed first=split(raw,link), second=split(subject,link);
        if(!first.artist.isEmpty()&&!first.title.isEmpty())return first;
        if(!second.artist.isEmpty()&&!second.title.isEmpty())return second;
        if(!first.title.isEmpty()&&first.title.length()<=300&&!first.title.contains("\n"))return first;
        if(!second.title.isEmpty()&&second.title.length()<=300)return second;
        return new Parsed("","",link);
    }
    static Parsed lookup(String link){
        try{
            URL url=new URL(link);
            for(int redirects=0;redirects<5;redirects++){
                if(!"https".equals(url.getProtocol())||!hostAllowed(url.getHost())||url.getUserInfo()!=null||(url.getPort()!=-1&&url.getPort()!=443))return null;
                HttpURLConnection c=(HttpURLConnection)url.openConnection();
                c.setInstanceFollowRedirects(false);c.setConnectTimeout(6000);c.setReadTimeout(7000);
                c.setRequestProperty("User-Agent","Mozilla/5.0 (Android) Radio2007/0.4.0");
                c.setRequestProperty("Accept","text/html");
                try{
                    int code=c.getResponseCode();
                    if(code>=300&&code<400){String location=c.getHeaderField("Location");if(location==null)return null;url=new URL(url,location);continue;}
                    if(code!=200)return null;
                    ByteArrayOutputStream data=new ByteArrayOutputStream();
                    try(InputStream in=c.getInputStream()){
                        byte[] b=new byte[8192];int n;
                        while((n=in.read(b))!=-1){if(data.size()+n>2*1024*1024)break;data.write(b,0,n);}
                    }
                    String html=new String(data.toByteArray(),StandardCharsets.UTF_8);
                    Matcher scripts=Pattern.compile("(?is)<script\\b[^>]*type\\s*=\\s*['\"]application/ld\\+json['\"][^>]*>(.*?)</script>").matcher(html);
                    while(scripts.find()){
                        try{Parsed p=structured(new JSONTokener(scripts.group(1)).nextValue(),link,0);if(p!=null)return p;}catch(Exception ignored){}
                    }
                    Matcher title=Pattern.compile("(?is)<title[^>]*>(.*?)</title>").matcher(html);
                    if(title.find()){
                        String decoded=Html.fromHtml(title.group(1),Html.FROM_HTML_MODE_LEGACY).toString().trim();
                        if(decoded.toLowerCase(java.util.Locale.ROOT).endsWith("shazam")){
                            Parsed p=split(decoded,link);
                            if(!p.artist.isEmpty()&&!p.title.isEmpty())return p;
                        }
                    }
                    return null;
                }finally{c.disconnect();}
            }
        }catch(Exception ignored){}
        return null;
    }
    private static Parsed structured(Object obj,String link,int depth){
        if(depth>10)return null;
        if(obj instanceof JSONArray){
            JSONArray a=(JSONArray)obj;for(int i=0;i<a.length();i++){Parsed p=structured(a.opt(i),link,depth+1);if(p!=null)return p;}return null;
        }
        if(!(obj instanceof JSONObject))return null;
        JSONObject o=(JSONObject)obj;
        if(o.optString("@type").contains("MusicRecording")){
            String title=o.optString("name",""),artist="";
            Object by=o.opt("byArtist");
            if(by instanceof JSONObject)artist=((JSONObject)by).optString("name","");
            else if(by instanceof JSONArray){
                JSONArray a=(JSONArray)by;StringBuilder names=new StringBuilder();
                for(int i=0;i<a.length();i++){JSONObject entry=a.optJSONObject(i);if(entry!=null){String name=entry.optString("name","");if(!name.isEmpty()){if(names.length()>0)names.append(", ");names.append(name);}}}
                artist=names.toString();
            }else if(by instanceof String)artist=(String)by;
            if(!title.isEmpty()&&!artist.isEmpty())return new Parsed(artist,title,link);
        }
        java.util.Iterator<String> keys=o.keys();
        while(keys.hasNext()){Parsed p=structured(o.opt(keys.next()),link,depth+1);if(p!=null)return p;}
        return null;
    }
}

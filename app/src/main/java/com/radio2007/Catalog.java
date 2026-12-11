package com.radio2007;

import android.content.Context;
import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class Catalog {
    static final String[] HOSTS={"https://de1.api.radio-browser.info","https://nl1.api.radio-browser.info","https://de2.api.radio-browser.info"};
    // Broad searches also find variants such as melodic death metal, pop punk, etc.
    static final String[] TAGS={"emo","screamo","metal","alternative","punk","hardcore","indie rock","shoegaze","goth","darkwave","grunge","post rock","post-rock","dream pop","nu metal","post-hardcore","post hardcore","math rock","metalcore","deathcore","industrial rock","industrial metal"};
    private final File cache;
    Catalog(Context context) { cache=new File(context.getFilesDir(),"stations.json"); }
    static JSONArray request(String path) throws Exception {
        Exception last=null;
        for(String host:HOSTS) {
            HttpURLConnection c=null;
            try {
                c=(HttpURLConnection)new URL(host+path).openConnection();
                c.setConnectTimeout(6500); c.setReadTimeout(10000);
                c.setRequestProperty("User-Agent","Radio2007/0.1.0 (github.com/knowsbetteralex/Radio2007)");
                c.setRequestProperty("Accept","application/json");
                try(InputStream in=c.getInputStream()) { return new JSONArray(read(in)); }
            } catch(Exception e){last=e;} finally {if(c!=null)c.disconnect();}
        }
        throw new IOException("Radio Browser unavailable",last);
    }
    static String read(InputStream in) throws IOException {
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        byte[] chunk=new byte[8192]; int n;
        while((n=in.read(chunk))!=-1) {b.write(chunk,0,n); if(b.size()>30*1024*1024)throw new IOException("Response too large");}
        return b.toString("UTF-8");
    }
    List<Station> cached() {
        try(FileInputStream in=new FileInputStream(cache)){return parse(new JSONArray(read(in)));}
        catch(Exception e){return new ArrayList<>();}
    }
    static List<Station> parse(JSONArray a) {
        List<Station> list=new ArrayList<>();
        for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null){Station s=new Station(o);if(s.valid())list.add(s);}}
        return list;
    }
    interface Progress {void update(List<Station> stations, int completed, int total, int failures);}
    List<Station> refresh(Progress progress) throws Exception {
        Map<String,Station> byUrl=new LinkedHashMap<>();
        for(Station s:cached())byUrl.put(s.url,s);
        java.util.concurrent.ExecutorService pool=java.util.concurrent.Executors.newFixedThreadPool(4);
        java.util.concurrent.CompletionService<List<Station>> queue=new java.util.concurrent.ExecutorCompletionService<>(pool);
        for(String tag:TAGS)queue.submit(()->{
            List<Station> result=new ArrayList<>();
            for(int offset=0;;offset+=500) {
                JSONArray a=request("/json/stations/bytag/"+URLEncoder.encode(tag,"UTF-8").replace("+","%20")+"?hidebroken=true&order=url&limit=500&offset="+offset);
                result.addAll(parse(a));
                if(a.length()<500)break;
            }
            return result;
        });
        int failures=0;
        Map<String,Station> fresh=new LinkedHashMap<>();
        try {
            for(int i=1;i<=TAGS.length;i++){
                try{for(Station s:queue.take().get()){fresh.putIfAbsent(s.url,s);byUrl.put(s.url,s);}}
                catch(java.util.concurrent.ExecutionException e){failures++;}
                progress.update(sorted(byUrl.values()),i,TAGS.length,failures);
            }
        }finally{pool.shutdownNow();}
        if(failures==TAGS.length)throw new IOException("All catalog requests failed");
        List<Station> result=sorted((failures==0?fresh:byUrl).values());
        if(!result.isEmpty())save(result);
        return result;
    }
    static List<Station> sorted(Collection<Station> input) {
        List<Station> result=new ArrayList<>(input);
        result.sort((a,b)->Integer.compare(b.votes,a.votes));
        return result;
    }
    private void save(List<Station> list)throws IOException {
        JSONArray array=new JSONArray();for(Station s:list)array.put(s.data);
        android.util.AtomicFile f=new android.util.AtomicFile(cache);FileOutputStream out=null;
        try{out=f.startWrite();out.write(array.toString().getBytes(StandardCharsets.UTF_8));f.finishWrite(out);}
        catch(IOException e){if(out!=null)f.failWrite(out);throw e;}
    }
    static void click(Station s){
        HttpURLConnection c=null;
        try{
            c=(HttpURLConnection)new URL(HOSTS[0]+"/json/url/"+s.id).openConnection();
            c.setConnectTimeout(5000);c.setReadTimeout(5000);
            c.setRequestProperty("User-Agent","Radio2007/0.1.0");
            try(InputStream in=c.getInputStream()){read(in);}
        }catch(Exception ignored){}finally{if(c!=null)c.disconnect();}
    }
}

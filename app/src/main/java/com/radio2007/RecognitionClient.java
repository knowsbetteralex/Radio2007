package com.radio2007;
import android.content.Context;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

// Personal token stored in private non-backup app storage.
final class RecognitionClient {
    private static File keyFile(Context c){return new File(c.getNoBackupFilesDir(),"recognition-token");}
    static String token(Context c){
        try(FileInputStream in=new FileInputStream(keyFile(c))){
            byte[] b=new byte[4096];int n=in.read(b);return n<0?"":new String(b,0,n,StandardCharsets.UTF_8).trim();
        }catch(IOException e){return "";}
    }
    static void setToken(Context c,String token)throws IOException{
        File file=keyFile(c);
        if(token.trim().isEmpty()){if(file.exists()&&!file.delete())throw new IOException("Unable to remove token");return;}
        if(token.length()>4000||token.contains("\r")||token.contains("\n"))throw new IOException("Invalid token");
        android.util.AtomicFile atomic=new android.util.AtomicFile(file);FileOutputStream out=null;
        try{out=atomic.startWrite();out.write(token.trim().getBytes(StandardCharsets.UTF_8));atomic.finishWrite(out);}
        catch(IOException e){if(out!=null)atomic.failWrite(out);throw e;}
    }
    static final class ApiError extends IOException {
        final int code;
        ApiError(int code){super("Recognition API error");this.code=code;}
    }
    static Track recognize(String token,byte[] wav,String station)throws Exception{
        String boundary="Radio2007-"+UUID.randomUUID();
        HttpURLConnection c=(HttpURLConnection)new URL("https://api.audd.io/").openConnection();
        c.setRequestMethod("POST");c.setDoOutput(true);c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(12000);c.setReadTimeout(25000);
        c.setRequestProperty("User-Agent","Radio2007/0.3.0");
        c.setRequestProperty("Content-Type","multipart/form-data; boundary="+boundary);
        byte[] first=("--"+boundary+"\r\nContent-Disposition: form-data; name=\"api_token\"\r\n\r\n"+token+"\r\n--"+boundary+"\r\nContent-Disposition: form-data; name=\"file\"; filename=\"radio.wav\"\r\nContent-Type: audio/wav\r\n\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] last=("\r\n--"+boundary+"--\r\n").getBytes(StandardCharsets.UTF_8);
        c.setFixedLengthStreamingMode(first.length+wav.length+last.length);
        try{
            try(OutputStream out=c.getOutputStream()){out.write(first);out.write(wav);out.write(last);}
            int status=c.getResponseCode();
            InputStream raw=status>=200&&status<300?c.getInputStream():c.getErrorStream();
            if(raw==null)throw new ApiError(status);
            JSONObject json;
            try(InputStream in=raw){json=new JSONObject(Catalog.read(in));}
            if(!"success".equals(json.optString("status"))){
                JSONObject error=json.optJSONObject("error");
                throw new ApiError(error==null?status:error.optInt("error_code",status));
            }
            if(status<200||status>=300)throw new ApiError(status);
            JSONObject result=json.optJSONObject("result");
            if(result==null)return null;
            String title=result.optString("title","").trim();
            return title.isEmpty()?null:new Track(result.optString("artist",""),title,station);
        }finally{c.disconnect();}
    }
}

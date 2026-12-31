package vn.landroplocal.transfer;
import java.net.*;
import java.io.*;
import java.security.MessageDigest;
import java.security.cert.*;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.net.ssl.*;
import org.json.*;

class Link {
    final String base,key,pin;
    final SSLSocketFactory sockets;
    Link(String url,String session,String fingerprint)throws Exception{
        base=url;key=session;pin=fingerprint;
        if(pin.isEmpty()){
            if(!base.startsWith("http://"))throw new SecurityException();
            sockets=null;return;
        }
        if(!base.startsWith("https://")||!pin.matches("[0-9a-f]{64}"))throw new SecurityException();
        SSLContext ctx=SSLContext.getInstance("TLS");
        ctx.init(null,new TrustManager[]{new X509TrustManager(){
            public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}
            public void checkClientTrusted(X509Certificate[] chain,String auth)throws CertificateException{throw new CertificateException();}
            public void checkServerTrusted(X509Certificate[] chain,String auth)throws CertificateException{
                if(chain==null||chain.length==0||!match(chain[0]))throw new CertificateException("PC mismatch");
                chain[0].checkValidity();
            }
        }},null);
        sockets=ctx.getSocketFactory();
    }
    static String hex(byte[] bytes){
        StringBuilder b=new StringBuilder();
        for(byte x:bytes)b.append(String.format(java.util.Locale.US,"%02x",x&255));
        return b.toString();
    }
    boolean match(java.security.cert.Certificate certificate){
        try{return pin.equals(hex(MessageDigest.getInstance("SHA-256").digest(certificate.getEncoded())));}
        catch(Exception e){return false;}
    }
    HttpURLConnection open(String path)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(base+"/"+path).openConnection(Proxy.NO_PROXY);
        if(sockets!=null){
            HttpsURLConnection https=(HttpsURLConnection)c;
            https.setSSLSocketFactory(sockets);
            https.setHostnameVerifier((host,session)->{
                try{return host.equals(https.getURL().getHost())&&match(session.getPeerCertificates()[0]);}
                catch(Exception e){return false;}
            });
        }
        c.setConnectTimeout(4500);c.setReadTimeout(90000);c.setInstanceFollowRedirects(false);return c;
    }
    Object post(String path,JSONObject value)throws Exception{
        byte[] data=value.toString().getBytes("UTF-8");return request(path,data,data.length,null);
    }
    Object request(String path,byte[] bytes,int count,String checksum)throws Exception{
        HttpURLConnection c=open(path);
        try{
            c.setRequestMethod("POST");c.setRequestProperty("X-Lan",key.isEmpty()?"pairing":key);
            if(checksum!=null)c.setRequestProperty("X-SHA256",checksum);
            c.setRequestProperty("Content-Type",path.startsWith("chunk?")?"application/octet-stream":"application/json");
            c.setDoOutput(true);c.setFixedLengthStreamingMode(count);
            try(OutputStream out=c.getOutputStream()){out.write(bytes,0,count);}
            int rc=c.getResponseCode();
            if(rc==401)throw new SecurityException();
            if(rc==403)throw new ProtocolException("PC chưa cấp quyền hoặc quyền đã hết hạn.");
            if(rc==404)throw new ProtocolException("File hoặc phiên gửi không còn trên máy chủ.");
            if(rc==409)throw new ProtocolException("Kiểm tra nơi nhận hoặc file đang gửi.");
            if(rc==410)throw new ProtocolException("Thư mục đã bị thu hồi.");
            if(rc==422)throw new ProtocolException("Nội dung không khớp SHA-256. Hãy gửi lại.");
            if(rc==429)throw new ProtocolException("Chờ 1 phút trước khi thử lại.");
            if(rc==507)throw new ProtocolException("Máy chủ không đủ chỗ trống.");
            if(rc!=200)throw new IOException("HTTP "+rc);
            try(InputStream in=c.getInputStream();ByteArrayOutputStream buf=new ByteArrayOutputStream()){
                byte[] b=new byte[32768];int n;
                while((n=in.read(b))!=-1)buf.write(b,0,n);
                return new JSONTokener(buf.toString("UTF-8")).nextValue();
            }
        }finally{c.disconnect();}
    }
    interface Progress{void show(int percent,long sent);}
    interface StreamSource{InputStream open()throws IOException;}
    void send(InputStream in,String name,long size,String to,String mode,String folder,BackupProgress progress)throws Exception{
        final InputStream[] holder=new InputStream[]{in};
        send(()->{
            InputStream s=holder[0];
            holder[0]=null;
            if(s==null)throw new IOException("Stream closed");
            return s;
        },name,size,to,mode,folder,"",0,(pct,sent)->progress.show(pct),new AtomicBoolean(false));
    }
    interface BackupProgress{void show(int percent);}
    void send(StreamSource src,String name,long size,Object to,String mode,String folder,String batch,int expected,Progress progress,AtomicBoolean canceled)throws Exception{
        JSONObject startReq=new JSONObject().put("name",name).put("size",size).put("to",to).put("verify",true).put("mode",mode).put("folder",folder);
        if(batch!=null&&!batch.isEmpty()){startReq.put("batch",batch);startReq.put("expected",expected);}
        String id=(String)post("start",startReq);
        long offset=0;
        int retries=0;
        byte[] bytes=new byte[2*1024*1024];
        try{
            while(true){
                if(canceled.get()||Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                try(InputStream in=src.open()){
                    if(in==null)throw new IOException("Không đọc được file");
                    MessageDigest digest=MessageDigest.getInstance("SHA-256");
                    long pos=0;
                    while(pos<offset){
                        if(canceled.get()||Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                        int skipNeed=(int)Math.min(bytes.length,offset-pos);
                        int n=in.read(bytes,0,skipNeed);
                        if(n<0)throw new EOFException();
                        digest.update(bytes,0,n);
                        pos+=n;
                    }
                    long sent=offset;
                    do{
                        if(canceled.get()||Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                        int need=(int)Math.min(bytes.length,size-sent),read=0;
                        while(read<need){
                            int n=in.read(bytes,read,need-read);
                            if(n<0)throw new EOFException();
                            read+=n;
                        }
                        digest.update(bytes,0,read);
                        String hash=sent+read==size?hex(digest.digest()):null;
                        long next=((Number)request("chunk?id="+id+"&offset="+sent,bytes,read,hash)).longValue();
                        if(next!=sent+read)throw new IOException();
                        sent=next;offset=sent;retries=0;
                        progress.show(size==0?100:(int)(sent*100/size),sent);
                    }while(sent<size);
                    id=null;
                    return;
                }catch(IOException e){
                    if(e instanceof InterruptedIOException||e instanceof ProtocolException||canceled.get()||Thread.currentThread().isInterrupted())throw e;
                    if(++retries>3)throw e;
                    try{Thread.sleep(1000L*retries);}catch(InterruptedException ie){throw new InterruptedIOException();}
                    try{
                        Object off=post("offset?id="+id,new JSONObject());
                        if(off instanceof JSONObject&&((JSONObject)off).optBoolean("complete")){id=null;progress.show(100,size);return;}
                        offset=((Number)off).longValue();
                    }catch(Exception queryErr){
                        if(queryErr instanceof SecurityException||queryErr instanceof ProtocolException)throw queryErr;
                        offset=0;
                    }
                }
            }
        }finally{
            if(id!=null)try{post("cancel?id="+id,new JSONObject());}catch(Exception ignored){}
        }
    }
}

package vn.landroplocal.transfer;
import android.content.*;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import android.provider.OpenableColumns;
import java.io.*;
import java.util.*;

class Uploader {
    static class Item {
        final Uri uri;
        final String name,folder,mode,batch;
        final Object to;
        final int expected;
        long size=-1;
        Item(Uri uri,String name,long size,String folder,String mode,Object to,String batch,int expected){
            this.uri=uri;this.name=name;this.size=size;this.folder=folder;this.mode=mode;this.to=to;this.batch=batch;this.expected=expected;
        }
    }

    static List<Item> collectFiles(Context ctx,List<Uri> uris,String folder,String mode,Object to){
        List<Item> out=new ArrayList<>();
        for(Uri u:uris){
            Meta m=inspectNameSize(ctx,u);
            out.add(new Item(u,m.name,m.size,folder,mode,to,"",0));
        }
        return out;
    }

    static List<Item> collectTree(Context ctx,Uri treeUri,Object to)throws IOException{
        ContentResolver cr=ctx.getContentResolver();
        String rootId=DocumentsContract.getTreeDocumentId(treeUri);
        String rootName=queryDisplayName(cr,DocumentsContract.buildDocumentUriUsingTree(treeUri,rootId));
        if(rootName==null||rootName.trim().isEmpty())rootName="ThuMuc";
        class Node{final String docId,relFolder;Node(String d,String f){docId=d;relFolder=f;}}
        ArrayDeque<Node> q=new ArrayDeque<>();
        q.add(new Node(rootId,rootName));
        Set<String> seen=new HashSet<>();
        List<Item> raw=new ArrayList<>();
        String batch=UUID.randomUUID().toString();
        while(!q.isEmpty()){
            Node n=q.removeFirst();
            if(!seen.add(n.docId))continue;
            Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(treeUri,n.docId);
            try(Cursor c=cr.query(children,new String[]{Document.COLUMN_DOCUMENT_ID,Document.COLUMN_DISPLAY_NAME,Document.COLUMN_MIME_TYPE,Document.COLUMN_SIZE},null,null,null)){
                if(c==null)throw new IOException("Không đọc được thư mục.");
                while(c.moveToNext()){
                    String id=c.getString(0),name=c.getString(1),mime=c.getString(2);
                    if(name==null||name.startsWith("."))continue;
                    if(Document.MIME_TYPE_DIR.equals(mime)){
                        q.addLast(new Node(id,n.relFolder+"/"+name));
                    }else{
                        long sz=c.isNull(3)?-1:c.getLong(3);
                        raw.add(new Item(DocumentsContract.buildDocumentUriUsingTree(treeUri,id),name,sz,n.relFolder,"send",to,batch,0));
                    }
                }
            }
        }
        List<Item> out=new ArrayList<>(raw.size());
        for(Item x:raw)out.add(new Item(x.uri,x.name,x.size,x.folder,x.mode,x.to,x.batch,raw.size()));
        return out;
    }

    static class Meta{String name;long size;Meta(String n,long s){name=n;size=s;}}

    static String queryDisplayName(ContentResolver cr,Uri u){
        try(Cursor c=cr.query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(c!=null&&c.moveToFirst()&&!c.isNull(0))return c.getString(0);
        }catch(Exception ignored){}
        return null;
    }

    static Meta inspectNameSize(Context ctx,Uri uri){
        ContentResolver cr=ctx.getContentResolver();
        String title=null;long length=-1;
        try(Cursor c=cr.query(uri,new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE},null,null,null)){
            if(c!=null&&c.moveToFirst()){
                if(!c.isNull(0))title=c.getString(0);
                if(!c.isNull(1))length=c.getLong(1);
            }
        }catch(Exception ignored){}
        if(title==null||title.trim().isEmpty()){
            String seg=uri.getLastPathSegment();
            title=(seg!=null&&!seg.trim().isEmpty())?seg.substring(seg.lastIndexOf('/')+1):("file_"+System.currentTimeMillis());
        }
        if(length<=0){
            try(AssetFileDescriptor afd=cr.openAssetFileDescriptor(uri,"r")){
                if(afd!=null&&afd.getLength()>0)length=afd.getLength();
            }catch(Exception ignored){}
        }
        return new Meta(title,length);
    }

    static File stageToTempIfNeeded(Context ctx,Item item)throws IOException{
        ContentResolver cr=ctx.getContentResolver();
        if(item.size>0){
            try(InputStream probe=cr.openInputStream(item.uri)){
                if(probe==null)throw new IOException("Không có quyền đọc file: "+item.name);
            }
            return null;
        }
        File temp=File.createTempFile("push",".tmp",ctx.getCacheDir());
        try(InputStream in=cr.openInputStream(item.uri)){
            if(in==null)throw new IOException("Không đọc được file: "+item.name);
            try(OutputStream out=new FileOutputStream(temp)){
                byte[] buf=new byte[65536];int n;
                while((n=in.read(buf))!=-1){
                    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                    out.write(buf,0,n);
                }
            }
        }catch(Exception e){
            temp.delete();
            if(e instanceof IOException)throw (IOException)e;
            throw new IOException(e);
        }
        item.size=temp.length();
        return temp;
    }
}

package com.dpsmpx.lethalmetal;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/** Immutable, small in-memory assets, with independent stream cursors. */
public final class ResourceBytes {
    public static final int MAX_BYTES=256*1024;
    public interface Loader {InputStream open(String name)throws IOException;}
    private final Loader loader;
    private final Map<String,byte[]> cache=new HashMap<>();
    private int total,loads;
    public ResourceBytes(Loader loader){this.loader=loader;}
    public static byte[] read(InputStream input,int limit)throws IOException{
        ByteArrayOutputStream output=new ByteArrayOutputStream();
        byte[] buf=new byte[4096];
        int n;
        while((n=input.read(buf))!=-1){
            if(n==0){int b=input.read();if(b==-1)break;output.write(b);}
            else output.write(buf,0,n);
            if(output.size()>limit)throw new IOException("Resource exceeds size limit");
        }
        return output.toByteArray();
    }
    private synchronized byte[] load(String name)throws IOException{
        byte[] data=cache.get(name);
        if(data!=null)return data;
        try(InputStream s=loader.open(name)){data=read(s,MAX_BYTES);}
        loads++;
        if(total+data.length<=MAX_BYTES){cache.put(name,data);total+=data.length;}
        return data;
    }
    public InputStream open(String name)throws IOException{return new ByteArrayInputStream(load(name));}
    public InputStream slice(String name,int offset,int length)throws IOException{
        byte[] data=load(name);
        if(offset<0||length<0||(long)offset+length>data.length)throw new IOException("Invalid resource slice: "+name);
        return new ByteArrayInputStream(data,offset,length);
    }
    public synchronized int cachedBytes(){return total;}
    public synchronized int loads(){return loads;}
}

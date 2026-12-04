package com.dpsmpx.lethalmetal;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/** Index of the original little-endian resource archives. */
public final class ResourceIndex {
    public static final class Entry {
        public final String file;
        public final int offset,size;
        Entry(String file,int offset,int size){this.file=file;this.offset=offset;this.size=size;}
    }
    private final Map<String,Entry> entries=new LinkedHashMap<>();
    private static int u16(DataInputStream s)throws IOException{
        return s.readUnsignedByte()|(s.readUnsignedByte()<<8);
    }
    private static long u32(DataInputStream s)throws IOException{
        return Integer.toUnsignedLong(s.readUnsignedByte()|(s.readUnsignedByte()<<8)|(s.readUnsignedByte()<<16)|(s.readUnsignedByte()<<24));
    }
    public void addArchive(String name,InputStream input)throws IOException{
        // Count actual bytes instead of assuming InputStream.available() is the file size.
        byte[] bytes=ResourceBytes.read(input,ResourceBytes.MAX_BYTES);
        DataInputStream s=new DataInputStream(new java.io.ByteArrayInputStream(bytes));
        int count=u16(s);
        long end=2L+12L*count;
        if(count==0||end>bytes.length)throw new IOException("Invalid archive header: "+name);
        Map<String,Entry> pending=new LinkedHashMap<>();
        for(int i=0;i<count;i++){
            byte[] idBytes=new byte[4];s.readFully(idBytes);
            String id=new String(idBytes,StandardCharsets.US_ASCII);
            long offset=u32(s),size=u32(s);
            if(offset!=end||size<=0||offset+size>bytes.length||entries.containsKey(id)||pending.containsKey(id))
                throw new IOException("Invalid resource entry "+id+" in "+name);
            pending.put(id,new Entry(name,(int)offset,(int)size));
            end=offset+size;
        }
        if(end!=bytes.length)throw new IOException("Unexpected trailing archive bytes: "+name);
        entries.putAll(pending);
    }
    public Entry entry(String id){
        Entry e=entries.get(id);
        if(e==null)throw new IllegalArgumentException("Unknown original resource: "+id);
        return e;
    }
    public int count(){return entries.size();}
}

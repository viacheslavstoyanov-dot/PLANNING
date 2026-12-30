package org.json;
import java.util.HashMap;
public class JSONObject {
 private final HashMap<String,Object> m=new HashMap<>();
 public JSONObject put(String k,Object v){m.put(k,v);return this;}
 public String optString(String k){return optString(k,"");}
 public String optString(String k,String d){return m.containsKey(k)?String.valueOf(m.get(k)):d;}
 public boolean optBoolean(String k){return Boolean.TRUE.equals(m.get(k));}
 public int optInt(String k){return m.get(k) instanceof Number?((Number)m.get(k)).intValue():0;}
 public long optLong(String k){return m.get(k) instanceof Number?((Number)m.get(k)).longValue():0;}
}

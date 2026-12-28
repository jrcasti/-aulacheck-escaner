package cl.aulacheck.docente;

import org.json.JSONObject;
import javax.net.ssl.HttpsURLConnection;
import java.net.URL;
import java.io.*;
import java.nio.charset.StandardCharsets;

final class NativeRpc {
    // The administrator confirmed this exact deployment. It is a login URL,
    // not a credential or an API key. No UI permits replacing it.
    static final String ENDPOINT="https://script.google.com/macros/s/AKfycbwt1UfsTo29KhfJWLYiJr92GM50G2Zxhmsh2rvKlVcBXWEhsaQR8EDLSDl3n3b07-BA/exec";
    static final class RpcError extends Exception {
        final String code;
        RpcError(String code,String message){super(message);this.code=code;}
    }
    static JSONObject call(String action, JSONObject payload, String token) throws Exception {
        JSONObject envelope=new JSONObject().put("kind","aulacheck-native-v1").put("action",action)
            .put("payload",payload==null?new JSONObject():payload).put("token",token==null?"":token);
        byte[] body=envelope.toString().getBytes(StandardCharsets.UTF_8);
        if(body.length>47000)throw new RpcError("error","La solicitud es demasiado grande. Reduce el contenido.");
        URL next=new URL(ENDPOINT);
        for(int hop=0;hop<4;hop++){
            HttpsURLConnection c=(HttpsURLConnection)next.openConnection();
            try{
                c.setInstanceFollowRedirects(false);
                c.setConnectTimeout(22000);c.setReadTimeout(180000);
                c.setRequestProperty("Accept","application/json");
                c.setRequestProperty("Cache-Control","no-store");
                if(hop==0){
                    c.setRequestMethod("POST");c.setDoOutput(true);
                    c.setRequestProperty("Content-Type","application/json; charset=utf-8");c.setFixedLengthStreamingMode(body.length);
                    try(OutputStream out=c.getOutputStream()){out.write(body);}
                }else c.setRequestMethod("GET"); // ContentService uses a one-time GET redirect.
                int status=c.getResponseCode();
                if(status==301||status==302||status==303){
                    String h=c.getHeaderField("Location");
                    if(h==null)throw new RpcError("error","El portal devolvió una redirección inválida.");
                    URL u=new URL(next,h);
                    if(!"https".equals(u.getProtocol())||!"script.googleusercontent.com".equalsIgnoreCase(u.getHost())||u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443))
                        throw new RpcError("error","El servicio no está disponible para el acceso de AulaCheck. Comprueba la implementación del portal.");
                    next=u;continue;
                }
                if(status!=200)throw new RpcError("error","No se pudo acceder al servicio (HTTP "+status+").");
                String raw;
                try(InputStream in=c.getInputStream();ByteArrayOutputStream b=new ByteArrayOutputStream()){
                    byte[] buf=new byte[8192];int n,total=0;
                    while((n=in.read(buf))!=-1){total+=n;if(total>6_000_000)throw new RpcError("error","La respuesta es demasiado extensa.");b.write(buf,0,n);}
                    raw=b.toString("UTF-8");
                }
                JSONObject r;
                try{r=new JSONObject(raw);}catch(Exception ex){throw new RpcError("error","El portal aún no reconoce la app Android. Actualiza el portal a v0.7.0.");}
                if(!r.has("ok"))throw new RpcError("error","Actualiza el portal a v0.7.0 antes de usar la app.");
                if(!r.optBoolean("ok"))throw new RpcError(r.optString("code","error"),r.optString("message","No se pudo completar la operación."));
                JSONObject data=r.optJSONObject("data");
                if(data==null)throw new RpcError("error","El portal devolvió una respuesta no compatible. Comprueba v0.7.0.");
                return data;
            }finally{c.disconnect();}
        }
        throw new RpcError("error","No se pudo completar la conexión.");
    }
}

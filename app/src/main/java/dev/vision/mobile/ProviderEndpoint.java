package dev.vision.mobile;
import java.io.IOException;
import java.net.URI;
import java.net.URL;
/** An explicit local-only route; no redirects, proxy or cloud fallback. */
public final class ProviderEndpoint {
 public static final String LOCAL="http://127.0.0.1:8080/v1/chat/completions";
 private ProviderEndpoint(){}
 public static URL validate(String text,boolean localOnly)throws IOException{
  try {
   URI u=new URI(text);String host=u.getHost();int port=u.getPort();
   if(host==null||u.getRawUserInfo()!=null||u.getRawFragment()!=null||port==0||port>65535)throw new IOException("Invalid endpoint");
   boolean loop="http".equals(u.getScheme())&&"127.0.0.1".equals(host)&&port>0&&"/v1/chat/completions".equals(u.getRawPath())&&u.getRawQuery()==null;
   if(localOnly&&!loop&&LanProvider.allows(text))return u.toURL();/* a private-network server the user added and trusted (LanProvider) */
   if(localOnly&&!loop)throw new IOException("Local mode requires HTTP 127.0.0.1 with an explicit port and /v1/chat/completions");
   if(!localOnly&&!"https".equals(u.getScheme()))throw new IOException("Online mode requires HTTPS");
   return u.toURL();
  }catch(java.net.URISyntaxException|IllegalArgumentException|java.net.MalformedURLException e){throw new IOException("Invalid endpoint",e);}
 }
}

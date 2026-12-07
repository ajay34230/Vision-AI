package dev.vision.mobile;
import io.nayuki.qrcodegen.QrCode;
public class ClusterPairingTest {
 static int failed;static void ok(boolean c,String m){System.out.println((c?"PASS ":"FAIL ")+m);if(!c)failed++;}
 static boolean bad(String s){try{ClusterPairing.parse(s);return false;}catch(java.io.IOException e){return true;}}
 public static void main(String[] a)throws Exception{
  ClusterPairing.Worker w=new ClusterPairing.Worker("192.168.1.30",50052,"Ajay's Galaxy S10",5.5,12.3,"abc-123");
  String l=ClusterPairing.link(w);ok(l.startsWith("privatelm://worker?host=192.168.1.30&port=50052&name=Ajay%27s+Galaxy+S10&ram=5.50&bw=12.30&id=abc-123"),"link: "+l);
  ClusterPairing.Worker p=ClusterPairing.parse(l);ok(p.hostPort().equals("192.168.1.30:50052")&&p.name.equals("Ajay's Galaxy S10")&&p.ramGb==5.5&&p.bwGbps==12.3&&p.id.equals("abc-123"),"round trip");
  ok(bad("privatelm://worker?host=8.8.8.8&port=50052")&&bad("privatelm://worker?host=127.0.0.1&port=50052")&&bad("privatelm://worker?host=example.com&port=50052"),"public, loopback and named hosts refused");
  ok(bad("privatelm://worker?host=192.168.1.5&port=0")&&bad("privatelm://worker?host=192.168.1.5&port=70000")&&bad("privatelm://worker?host=192.168.1.5")&&bad("https://worker?host=192.168.1.5&port=1"),"bad port, missing port and wrong scheme refused");
  ok(bad(null)&&bad("")&&bad("privatelm://worker")&&bad("x".repeat(700)),"empty, null and oversized refused");
  ClusterPairing.Worker q=ClusterPairing.parse("privatelm://worker?host=10.0.0.4&port=50052&ram=-3&bw=nan&name=%00%01bad");ok(q.ramGb==0&&q.bwGbps==0&&q.name.equals("bad"),"negative numbers and control characters cleaned");
  QrCode qr=QrCode.encodeText(l,QrCode.Ecc.MEDIUM);ok(qr.size>=21&&qr.size<=100,"a QR code is produced for the link, size "+qr.size);
  if(failed>0){System.out.println(failed+" failed");System.exit(1);}System.out.println("ClusterPairingTest passed");}
}

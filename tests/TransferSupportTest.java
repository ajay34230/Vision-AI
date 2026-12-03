import dev.vision.mobile.TransferRepository;
import dev.vision.mobile.TransferSupport;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
public class TransferSupportTest {
 static int checks;static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);checks++;}
 interface Action{void run()throws Exception;}static void rejects(Action a){try{a.run();throw new AssertionError("expected rejection");}catch(Exception e){checks++;}}
 public static void main(String[] args)throws Exception{
  // policy
  check(TransferSupport.policyAllows(TransferSupport.Policy.WIFI_ONLY,new TransferSupport.NetworkState(true,false,true)),"wifi allowed");
  check(!TransferSupport.policyAllows(TransferSupport.Policy.WIFI_ONLY,new TransferSupport.NetworkState(false,true,false)),"cellular blocked by wifi-only");
  check(TransferSupport.policyAllows(TransferSupport.Policy.CELLULAR_ALLOWED,new TransferSupport.NetworkState(false,true,true)),"cellular allowed");
  check(TransferSupport.requiresDataConfirmation(10, true),"metered confirmation");
  check(TransferSupport.requiresDataConfirmation(200L*1024*1024,false),"large confirmation");
  check(!TransferSupport.requiresDataConfirmation(10,false),"small no confirmation");
  // network pause reasons
  check(TransferSupport.pauseReason(TransferSupport.NetworkChangeReason.WIFI_LOST).contains("Wi-Fi"),"pause reason");
  System.out.println("TransferSupportTest passed "+checks+" checks");
 }
}

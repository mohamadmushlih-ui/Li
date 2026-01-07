package com.ouc.tcp.app;

import com.ouc.tcp.test.TCP_Sender_SR;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.security.Key;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;

public class App_Sender {
    private static Key key;
    private static final int dataGroupSize = 100;
    private static int[] appData;
    private static TCP_Sender_SR tcpSender;
    private static boolean quickTestMode = false;

    static {
        appData = new int[100];
        tcpSender = new TCP_Sender_SR();
    }

    public static void setQuickTestMode(boolean quickMode) {
        quickTestMode = quickMode;
    }

    public static void main(String[] args) {
        System.out.println("** TCP_Sender: Starting data transmission automatically...");
        // 自动开始传输，不需要用户输入
        App_Sender.getKey("OUCnet2012$#@!");

        // 检查是否是快速测试模式
        int maxPackets = quickTestMode ? 1 : Integer.MAX_VALUE; // 超快速测试只发送1个包

        File fr = new File("ENCDA.tcp");
        String encStr = "";
        String dataStr = "";
        int dataNum = 0;
        int packetCount = 0;

        try {
            BufferedReader reader = new BufferedReader(new FileReader(fr));
            while ((encStr = reader.readLine()) != null && packetCount < maxPackets) {
                dataStr = App_Sender.getDesString(encStr);
                App_Sender.appData[dataNum++ % 100] = Integer.parseInt(dataStr);
                if (dataNum % 100 != 0) continue;
                tcpSender.rdt_send(packetCount, appData);
                packetCount++;
                Thread.sleep(1L); // 减少延迟以加快测试速度
            }
            reader.close();
            System.out.println("\n**************** TCP_Sender: Data sending ends. ****************\n");
        }
        catch (FileNotFoundException e) {
            e.printStackTrace();
        }
        catch (IOException e) {
            e.printStackTrace();
        }
        catch (InterruptedException e) {
            e.printStackTrace();
        }
    }

    private static void getKey(String strKey) {
        try {
            KeyGenerator _generator = KeyGenerator.getInstance("DES");
            SecureRandom secureRandom = SecureRandom.getInstance("SHA1PRNG");
            secureRandom.setSeed(strKey.getBytes());
            _generator.init(secureRandom);
            key = _generator.generateKey();
            _generator = null;
        }
        catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static String getDesString(String strMi) {
        Base64.Decoder base64De = Base64.getDecoder();
        byte[] byteMing = null;
        byte[] byteMi = null;
        String strMing = "";
        try {
            try {
                byteMi = base64De.decode(strMi);
                byteMing = App_Sender.getDesCode(byteMi);
                strMing = new String(byteMing, "UTF8");
            }
            catch (Exception e) {
                e.printStackTrace();
                base64De = null;
                byteMing = null;
                byteMi = null;
            }
        }
        finally {
            base64De = null;
            byteMing = null;
            byteMi = null;
        }
        return strMing;
    }

    private static byte[] getDesCode(byte[] byteD) {
        Cipher cipher;
        byte[] byteFina = null;
        try {
            try {
                cipher = Cipher.getInstance("DES");
                cipher.init(2, key);
                byteFina = cipher.doFinal(byteD);
            }
            catch (Exception e) {
                e.printStackTrace();
                Object cipher2 = null;
            }
        }
        finally {
            cipher = null;
        }
        return byteFina;
    }
}


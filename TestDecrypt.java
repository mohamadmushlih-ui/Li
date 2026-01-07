import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import java.security.Key;
import java.security.SecureRandom;

public class TestDecrypt {
    private static Key key;

    public static void main(String[] args) throws Exception {
        // 使用相同的密钥生成过程
        getKey("OUCnet2012$#@!");

        // 解密第一个数据行
        String encrypted = "VMBjYijjx98=";
        String decrypted = getDesString(encrypted);
        System.out.println("原始数据: " + encrypted);
        System.out.println("解密结果: " + decrypted);
        System.out.println("转换为整数: " + Integer.parseInt(decrypted));
    }

    private static void getKey(String strKey) throws Exception {
        KeyGenerator _generator = KeyGenerator.getInstance("DES");
        SecureRandom secureRandom = SecureRandom.getInstance("SHA1PRNG");
        secureRandom.setSeed(strKey.getBytes());
        _generator.init(secureRandom);
        key = _generator.generateKey();
    }

    private static String getDesString(String strMi) throws Exception {
        Base64.Decoder base64De = Base64.getDecoder();
        byte[] byteMi = base64De.decode(strMi);
        byte[] byteMing = getDesCode(byteMi);
        return new String(byteMing, "UTF8");
    }

    private static byte[] getDesCode(byte[] byteD) throws Exception {
        Cipher cipher = Cipher.getInstance("DES");
        cipher.init(Cipher.DECRYPT_MODE, key);
        return cipher.doFinal(byteD);
    }
}


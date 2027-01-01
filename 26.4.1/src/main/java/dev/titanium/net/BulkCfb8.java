package dev.titanium.net;

import java.security.GeneralSecurityException;
import java.security.Key;
import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;
import javax.crypto.Cipher;
import javax.crypto.ShortBufferException;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

public final class BulkCfb8 {
   private static final int CHUNK = 1024;
   private static final Map<Cipher, Secret> SECRETS = new WeakHashMap<>();
   private final Cipher block;
   private final byte[] window = new byte[16 + CHUNK];
   private final byte[] blocks = new byte[16 * CHUNK];

   private BulkCfb8(byte[] key, byte[] iv) throws GeneralSecurityException {
      this.block = Cipher.getInstance("AES/ECB/NoPadding");
      this.block.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"));
      System.arraycopy(iv, 0, this.window, 0, 16);
   }

   public static void remember(Cipher cipher, Key key, IvParameterSpec iv) {
      byte[] encoded = key.getEncoded();
      if (encoded != null && iv != null && iv.getIV().length == 16) {
         synchronized (SECRETS) {
            SECRETS.put(cipher, new Secret(encoded.clone(), iv.getIV()));
         }
      }
   }

   public static BulkCfb8 tryCreate(Cipher cipher) {
      Secret secret;
      synchronized (SECRETS) {
         secret = SECRETS.remove(cipher);
      }
      if (secret == null) {
         return null;
      }
      try {
         return verify(secret) ? new BulkCfb8(secret.key, secret.iv) : null;
      } catch (GeneralSecurityException | IllegalArgumentException e) {
         return null;
      }
   }

   private static boolean verify(Secret secret) throws GeneralSecurityException {
      byte[] plain = new byte[67];
      for (int i = 0; i < plain.length; i++) {
         plain[i] = (byte) (i * 31 + 7);
      }
      Cipher encrypt = Cipher.getInstance("AES/CFB8/NoPadding");
      encrypt.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(secret.key, "AES"), new IvParameterSpec(secret.iv));
      byte[] encrypted = encrypt.update(plain);
      byte[] output = new byte[plain.length];
      BulkCfb8 bulk = new BulkCfb8(secret.key, secret.iv);
      bulk.decrypt(encrypted, 0, 19, output, 0);
      bulk.decrypt(encrypted, 19, plain.length - 19, output, 19);
      return Arrays.equals(plain, output);
   }

   public void decrypt(byte[] input, int inputOffset, int length, byte[] output, int outputOffset) throws ShortBufferException {
      byte[] window = this.window;
      byte[] blocks = this.blocks;
      int done = 0;
      while (done < length) {
         int count = Math.min(CHUNK, length - done);
         System.arraycopy(input, inputOffset + done, window, 16, count);
         for (int i = 0; i < count; i++) {
            System.arraycopy(window, i, blocks, i << 4, 16);
         }
         this.block.update(blocks, 0, count << 4, blocks, 0);
         int target = outputOffset + done;
         for (int i = 0; i < count; i++) {
            output[target + i] = (byte) (window[16 + i] ^ blocks[i << 4]);
         }
         System.arraycopy(window, count, window, 0, 16);
         done += count;
      }
   }

   private record Secret(byte[] key, byte[] iv) {
   }
}

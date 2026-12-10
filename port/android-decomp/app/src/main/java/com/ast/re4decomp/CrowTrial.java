package com.ast.re4decomp;

import java.io.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Opt-in first-room experiment. Never modifies an import or a collected room. */
final class CrowTrial {
  private static final String HASH = "dacf7a2ce08902e16ea8a5fa50bedff48853f40a8ddf4c4f9637107dae66382e";
  static byte[] swap(byte[] stock) throws IOException {
    try {
      byte[] digest = MessageDigest.getInstance("SHA-256").digest(stock);
      for (int i=0; i<digest.length; i++) if ((digest[i]&255) != Integer.parseInt(HASH.substring(2*i,2*i+2),16))
        throw new IOException("This trial requires the original US Disc 1 enemy list.");
    } catch (NoSuchAlgorithmException e) { throw new IOException(e); }
    byte[] out = stock.clone();
    System.arraycopy(stock,0x10*32+12,out,0x20*32+12,6);
    System.arraycopy(stock,0x20*32+12,out,0x10*32+12,6);
    return out;
  }
  static File trial(File root) { return new File(root,"randomizer/r100-crows.esl"); }
  static String toggle(File root) throws IOException {
    File out=trial(root);
    if (out.exists()) {
      if (!out.delete()) throw new IOException("Could not disable the crow trial.");
      return "Crow trial off. Your previous room collection will be used on the next game start.";
    }
    File input=new File(root,"disc1/files/etc/emleon00.esl");
    byte[] data=new byte[8160];
    try(DataInputStream in=new DataInputStream(new FileInputStream(input))) {
      in.readFully(data); if(in.read()!=-1) throw new IOException("Unexpected enemy list size.");
    }
    data=swap(data);
    File dir=out.getParentFile();
    if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot create trial folder.");
    File tmp=File.createTempFile("r100-crows-", ".tmp", dir);
    try {
      try(FileOutputStream stream=new FileOutputStream(tmp)) { stream.write(data); stream.getFD().sync(); }
      if(!tmp.renameTo(out)) throw new IOException("Cannot enable the crow trial.");
    } finally { if(tmp.exists()) tmp.delete(); }
    return "Crow trial on. Start a new game with in-game item and enemy mods off. Collected rooms are temporarily bypassed; no need to delete them.";
  }
}

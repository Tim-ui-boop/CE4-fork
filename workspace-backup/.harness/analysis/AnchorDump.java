package com.ast.re4decomp;

/** Scratch: print the 15 anchor rows (door records and script jumps). */
public class AnchorDump {
  public static void main(String[] args) {
    for (int i = 0; i < DoorAnchors.ALL.length; i++) {
      DoorAnchors.Anchor a = DoorAnchors.ALL[i];
      System.out.println(String.format("%2d %s r%03x%s -> r%03x%s", i,
          a.hasDoor() ? "DOOR " : "JUMP ", a.srcRoom,
          a.hasDoor() ? String.format(":%d", a.srcArea) : "",
          a.dstRoom, a.jumpTarget != 0 ? String.format(" jumpTarget=r%03x", a.jumpTarget) : ""));
    }
  }
}

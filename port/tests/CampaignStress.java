package com.ast.re4decomp;
import java.io.*;
import java.nio.file.*;
import java.util.*;
class CampaignStress {
 public static void main(String[] a)throws Exception {
  File root=Files.createTempDirectory(Path.of(a[0]),"campaign-").toFile(),disc=new File(a[1]); Path dir=root.toPath().resolve("randomizer");
  System.out.println(root);
  for(boolean local:new boolean[]{false,true}){
   EnemyShuffle.PcSettings p=EnemyShuffle.PcSettings.presetDefault();
   p.enableDoors=p.enableItems=p.items.enemiesDropKeyItems=true;
   p.doors.sameStageOnly=local; p.items.enemyDrops=false;
   Set<String> carriers=new HashSet<>(), routes=new HashSet<>(); int drops=0, refused=0;
   for(int seed=1;seed<=(a.length>2?Integer.parseInt(a[2]):1000);seed++){
    EnemyShuffle.Result r=EnemyShuffle.dealRooms(root,disc,seed,EnemyShuffle.DEFAULT_OPTIONS,EnemyShuffle.NEW_DEFAULT_OPTIONS2,EnemyShuffle.DEFAULT_RATIOS,p);
    if(!r.ok)throw new AssertionError(seed+" "+r.message);
    List<String> cfg=Files.readAllLines(dir.resolve("config.txt"));
    if (!cfg.contains("seed=" + seed) || !Files.readString(dir.resolve("enemies/active")).trim().equals(Integer.toString(seed)))
      throw new AssertionError("Stale active seed " + seed);
    if (seed == 1) {
      Map<Path,byte[]> snapshot = new HashMap<>();
      for (String name : List.of("config.txt", "items.txt", "doors.txt", "enemies/active"))
        snapshot.put(dir.resolve(name), Files.readAllBytes(dir.resolve(name)));
      for (int i=0; i<8; i++) {
        Path file = dir.resolve("enemies/etc/emleon0" + i + ".esl");
        snapshot.put(file, Files.readAllBytes(file));
      }
      EnemyShuffle.Result rejected = EnemyShuffle.dealRooms(root, new File(root,"missing-disc"), 99999,
          EnemyShuffle.DEFAULT_OPTIONS, EnemyShuffle.NEW_DEFAULT_OPTIONS2, EnemyShuffle.DEFAULT_RATIOS, p);
      if (rejected.ok) throw new AssertionError("Missing disc accepted");
      for (Path file : snapshot.keySet())
        if (!Arrays.equals(snapshot.get(file), Files.readAllBytes(file))) throw new AssertionError(file);
      System.out.println("Refused deal preserved all 12 active files, local=" + local);
    }
    routes.add(Files.readString(dir.resolve("doors.txt")).replaceAll("(?m)^#.*$",""));
    Set<String> used=new HashSet<>();
    for(String row:Files.readAllLines(dir.resolve("items.txt")))if(row.startsWith("DROP ")){
     String[] f=row.split(" +"); int room=Integer.parseInt(f[1],16), slot=Integer.parseInt(f[2],16), at=slot*32;
     if(!used.add(room+":"+slot)||!cfg.contains("items_enemy_keys=1")||!cfg.contains("items_enemy_drops=0"))throw new AssertionError(seed+row);
     int matches=0;
     for(int i=0;i<8;i++){
      byte[] b=Files.readAllBytes(dir.resolve("enemies/etc/emleon0"+i+".esl"));
      if(at+32>b.length||(b[at]&1)==0||((b[at+24]&255)*256+(b[at+25]&255))!=room)continue;
      matches++; int id=b[at+1]&255,type=b[at+2]&255;
      if(EnemyRooms.keep(room,slot)||EnemyRooms.driven(room,slot)||!((id>=16&&id<=23)||(id>=27&&id<=31))||(type==6&&(id==19||id==20||id==30)))throw new AssertionError(seed+row);
      carriers.add(row+":"+id+":"+type);
     }
     if(matches!=1)throw new AssertionError(seed+row+" matches="+matches); drops++;
    }
    if (cfg.contains("items_enemy_keys=1") != !used.isEmpty()) throw new AssertionError("Stale drop flag " + seed);
    if(seed%100==0||seed==1)System.out.printf("local=%s seeds=%d distinct tables=%d drops=%d distinct assignments=%d refused=%d%n",local,seed,routes.size(),drops,carriers.size(),refused);
   }
  }
 }
}

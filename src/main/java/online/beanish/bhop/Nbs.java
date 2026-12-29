/* SPDX-License-Identifier: GPL-3.0-or-later */
package online.beanish.bhop;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Bounded parser for classic NBS and OpenNBS versions 1 through 6. */
public final class Nbs {
 public record Note(int tick,int instrument,int key,int velocity,int pan,int cents,int layer) {}
 public record Layer(int volume,int pan) {}
 public record Instrument(String sound,int key) {}
 public record Song(String title,String author,double tempo,int length,int vanilla,
                    List<Note> notes,List<Layer> layers,List<Instrument> custom,boolean loop,int loopCount,int loopStart) {}
 private static final class Reader {
  final DataInputStream in;
  Reader(byte[] data){in=new DataInputStream(new ByteArrayInputStream(data));}
  int b() throws IOException{return in.readUnsignedByte();}
  int u16() throws IOException{return b()|(b()<<8);}
  int i16() throws IOException{return (short)u16();}
  int i32() throws IOException{return u16()|(u16()<<16);}
  String text() throws IOException{int n=i32();if(n<0||n>65536||n>in.available())throw new IOException("Invalid NBS string length");return new String(in.readNBytes(n),StandardCharsets.UTF_8);}
 }
 public static Song parse(byte[] data) throws IOException {
  return parse(data,Map.of());
 }
 public static Song parse(byte[] data,Map<String,Instrument> overrides) throws IOException {
  if(data.length>16*1024*1024)throw new IOException("NBS file exceeds 16 MiB");
  Reader r=new Reader(data);int length=r.u16(),version=0,vanilla=10;
  if(length==0){version=r.b();if(version<1||version>6)throw new IOException("Unsupported NBS version: "+version);vanilla=r.b();if(version>=3)length=r.u16();}
  int height=r.u16();if(height>4096||vanilla<1||vanilla>20)throw new IOException("Invalid layer/instrument count");
  String title=r.text(),author=r.text(),original=r.text();r.text();double tempo=r.u16()/100.0;
  if(tempo<=0||tempo>100)throw new IOException("NBS tempo must be >0 and <=100");
  r.b();r.b();r.b();for(int i=0;i<5;i++)r.i32();r.text();
  boolean loop=false;int loops=0,start=0;
  if(version>=4){loop=r.b()!=0;loops=r.b();start=r.u16();}
  List<Note> notes=new ArrayList<>();int tick=-1,maxLayer=-1;
  for(int jump;(jump=r.u16())!=0;){
   tick+=jump;if(tick>720000)throw new IOException("NBS exceeds maximum timeline");int layer=-1;
   for(int step;(step=r.u16())!=0;){
    layer+=step;if(layer>=4096)throw new IOException("Note layer exceeds 4095");maxLayer=Math.max(maxLayer,layer);
    int ins=r.b(),key=r.b(),velocity=100,pan=100,cents=0;
    if(version>=4){velocity=r.b();pan=r.b();cents=r.i16();}
    if(key>87||velocity>100||pan>200)throw new IOException("Invalid note values");
    notes.add(new Note(tick,ins,key,velocity,pan,cents,layer));
    if(notes.size()>200000)throw new IOException("Too many NBS notes");
   }
  }
  List<Layer> layers=new ArrayList<>();
  // The entire layer section may be omitted, but a truncated section is invalid.
  boolean hasLayers=r.in.available()>0;
  for(int i=0;i<height;i++){
   int volume=100,pan=100;
   if(hasLayers){r.text();if(version>=4)r.b();volume=r.b();if(version>=2)pan=r.b();if(volume>100||pan>200)throw new IOException("Invalid layer values");}
   layers.add(new Layer(volume,pan));
  }
  List<Instrument> custom=new ArrayList<>();
  if(r.in.available()>0){int count=r.b();for(int i=0;i<count;i++){
   String name=r.text(),file=r.text();int key=r.b();r.b();String id=name.startsWith("minecraft:")?name.substring(10):name;
   if(id.equals("entity.firework.blast_far"))id="entity.firework_rocket.blast_far";
   // These custom NBS instruments are existing vanilla sounds, not uploaded audio.
   Instrument override=overrides.get(name);
   if(override!=null){custom.add(override);continue;}
   if(!Set.of("entity.experience_orb.pickup","block.portal.trigger","entity.firework_rocket.blast_far","block.sand.break").contains(id))id="";
   custom.add(new Instrument(id.isEmpty()?"":"minecraft:"+id,key));
  }}
  // Some legacy exporters under-report layer count. Missing layer metadata defaults
  // to full volume / centre, without changing any note or the stored NBS bytes.
  while(layers.size()<=maxLayer)layers.add(new Layer(100,100));
  for(Note n:notes)if(n.instrument()>=vanilla){int i=n.instrument()-vanilla;if(i>=custom.size()||custom.get(i).sound().isEmpty())throw new IOException("Unsupported custom NBS instrument: "+n.instrument());}
  length=Math.max(length,tick+1);if(length<1)throw new IOException("Empty NBS song");
  if(start>=length)throw new IOException("Invalid loop start");
  return new Song(title,original.isBlank()?author:original,tempo,length,vanilla,List.copyOf(notes),List.copyOf(layers),List.copyOf(custom),loop,loops,start);
 }
}

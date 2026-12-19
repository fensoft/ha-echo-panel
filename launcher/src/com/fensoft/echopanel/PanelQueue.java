package com.fensoft.echopanel;
public final class PanelQueue {
 private final java.util.ArrayDeque<String[]> pending=new java.util.ArrayDeque<>();
 public synchronized void add(String action,String value){if(pending.size()>=32)throw new IllegalStateException("Command queue full");pending.add(new String[]{action,value});}
 public synchronized String[] poll(){return pending.poll();}
}

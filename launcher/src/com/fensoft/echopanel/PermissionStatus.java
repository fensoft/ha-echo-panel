package com.fensoft.echopanel;

/** Tri-state results: absent evidence must not be reported as a successful check. */
public final class PermissionStatus {
 private PermissionStatus() {}
 public static Boolean granted(int[] flags,int index) {
  if(flags==null||index<0||index>=flags.length)return null;
  return (flags[index]&2)!=0; // PackageInfo.REQUESTED_PERMISSION_GRANTED
 }
 public static Boolean systemReadOnly(Iterable<String> lines) {
  for(String line:lines){
   String[] fields=line.trim().split("\\s+");
   if(fields.length<4||!"/system".equals(fields[1]))continue;
   for(String option:fields[3].split(",")){
    if("ro".equals(option))return true;
    if("rw".equals(option))return false;
   }
  }
  return null;
 }
}

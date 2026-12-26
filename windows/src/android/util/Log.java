package android.util;
public class Log{public static int e(String a,String b,Throwable c){System.err.println(a+": "+b);c.printStackTrace();return 0;}}
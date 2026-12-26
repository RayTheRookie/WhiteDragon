package android.net;
public class Uri{String s;Uri(String s){this.s=s;}public static Uri parse(String s){return new Uri(s);}public String toString(){return s;}}
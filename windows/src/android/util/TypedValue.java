package android.util;
public class TypedValue{public static final int COMPLEX_UNIT_SP=2;public static float applyDimension(int u,float v,DisplayMetrics d){return v*d.density;}}
package android.text;
public interface InputFilter{class LengthFilter implements InputFilter{public int length;public LengthFilter(int n){length=n;}}}
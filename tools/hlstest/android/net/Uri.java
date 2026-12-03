package android.net;

public final class Uri {
    private final String value;
    private Uri(String value) { this.value = value; }
    public static Uri parse(String s) { return new Uri(s); }
    public String toString() { return value; }
    public String getPath() {
        int scheme = value.indexOf("://");
        int start = scheme < 0 ? 0 : value.indexOf('/', scheme + 3);
        if (start < 0) return "";
        int q = value.indexOf('?', start);
        return q < 0 ? value.substring(start) : value.substring(start, q);
    }
}

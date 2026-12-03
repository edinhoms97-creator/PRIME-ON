package androidx.media3.common;

/** Compile-time stub. */
public class PlaybackException extends Exception {
    public static final int ERROR_CODE_UNSPECIFIED = 0x3e8;
    public static final int ERROR_CODE_REMOTE_ERROR = 0x3e9;
    public static final int ERROR_CODE_BEHIND_LIVE_WINDOW = 0x3ea;
    public static final int ERROR_CODE_TIMEOUT = 0x3eb;
    public static final int ERROR_CODE_FAILED_RUNTIME_CHECK = 0x3ec;

    public static final int ERROR_CODE_IO_UNSPECIFIED = 0x7d0;
    public static final int ERROR_CODE_IO_NETWORK_CONNECTION_FAILED = 0x7d1;
    public static final int ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT = 0x7d2;
    public static final int ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE = 0x7d3;
    public static final int ERROR_CODE_IO_BAD_HTTP_STATUS = 0x7d4;
    public static final int ERROR_CODE_IO_FILE_NOT_FOUND = 0x7d5;
    public static final int ERROR_CODE_IO_NO_PERMISSION = 0x7d6;
    public static final int ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED = 0x7d7;
    public static final int ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE = 0x7d8;

    public static final int ERROR_CODE_PARSING_CONTAINER_MALFORMED = 0xbb9;
    public static final int ERROR_CODE_PARSING_MANIFEST_MALFORMED = 0xbba;
    public static final int ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED = 0xbbb;
    public static final int ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED = 0xbbc;

    public static final int ERROR_CODE_DECODER_INIT_FAILED = 0xfa1;
    public static final int ERROR_CODE_DECODER_QUERY_FAILED = 0xfa2;
    public static final int ERROR_CODE_DECODING_FAILED = 0xfa3;
    public static final int ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES = 0xfa4;
    public static final int ERROR_CODE_DECODING_FORMAT_UNSUPPORTED = 0xfa5;
    public static final int ERROR_CODE_DECODING_RESOURCES_RECLAIMED = 0xfa6;

    public final int errorCode;

    public PlaybackException(String message, Throwable cause, int errorCode) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public String getErrorCodeName() { return null; }
}

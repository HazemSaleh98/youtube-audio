package com.hazemsaleh.ytbg;

import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Request;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class NpDownloader extends Downloader {

    @Override
    public Response execute(Request request) throws IOException, ReCaptchaException {
        HttpURLConnection conn = (HttpURLConnection) new URL(request.url()).openConnection();
        conn.setRequestMethod(request.httpMethod());
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(30000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("User-Agent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36");
        Map<String, List<String>> headers = request.headers();
        if (headers != null) {
            for (Map.Entry<String, List<String>> e : headers.entrySet()) {
                if (e.getValue() == null) continue;
                for (String v : e.getValue()) conn.addRequestProperty(e.getKey(), v);
            }
        }
        byte[] data = request.dataToSend();
        if (data != null && data.length > 0) {
            conn.setDoOutput(true);
            try (OutputStream os = conn.getOutputStream()) { os.write(data); }
        }
        int code = conn.getResponseCode();
        InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
        String body = is == null ? "" : readAll(is);
        if (code == 429) throw new ReCaptchaException("rate limited", request.url());
        Map<String, List<String>> outHeaders = new HashMap<>();
        for (Map.Entry<String, List<String>> e : conn.getHeaderFields().entrySet()) {
            if (e.getKey() == null) continue;
            outHeaders.put(e.getKey(), new ArrayList<>(e.getValue()));
        }
        String latest = conn.getURL() == null ? request.url() : conn.getURL().toString();
        return new Response(code, conn.getResponseMessage(), outHeaders, body, latest);
    }

    private static String readAll(InputStream is) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
        is.close();
        return new String(bos.toByteArray(), "UTF-8");
    }
}

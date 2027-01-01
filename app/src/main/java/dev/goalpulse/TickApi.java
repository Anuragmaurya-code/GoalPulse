package dev.goalpulse;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The network boundary. Only Inbox queries and explicit completion requests are supported. */
final class TickApi {
    static final class Failure extends IOException {
        final int code;
        Failure(int code) { super("TickTick request failed");this.code=code; }
    }
    private static final DateTimeFormatter TIME=DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssZ",Locale.ROOT);
    private final String token;
    private final ZoneId device;
    TickApi(String token,ZoneId device) { this.token=token;this.device=device; }

    private String post(String path,JSONObject payload) throws IOException {
        URL url=new URL("https://api.ticktick.com/open/v1/"+path);
        HttpsURLConnection c=(HttpsURLConnection)url.openConnection();
        try {
            c.setInstanceFollowRedirects(false);
            c.setUseCaches(false);
            c.setConnectTimeout(10000);
            c.setReadTimeout(15000);
            c.setRequestMethod("POST");
            c.setRequestProperty("Authorization","Bearer "+token);
            c.setRequestProperty("Accept","application/json");
            c.setRequestProperty("Content-Type","application/json; charset=utf-8");
            c.setRequestProperty("X-Tz",device.getId());
            byte[] body=payload==null?new byte[0]:payload.toString().getBytes(StandardCharsets.UTF_8);
            c.setDoOutput(true);
            c.setFixedLengthStreamingMode(body.length);
            try(OutputStream out=c.getOutputStream()) { out.write(body); }
            int status=c.getResponseCode();
            if(status<200 || status>299) throw new Failure(status);
            if(payload==null) return "";
            try(InputStream in=c.getInputStream(); ByteArrayOutputStream data=new ByteArrayOutputStream()) {
                byte[] buffer=new byte[8192];
                int n;
                while ((n=in.read(buffer))!=-1) {
                    if(data.size()+n>4*1024*1024) throw new Failure(413);
                    data.write(buffer,0,n);
                }
                return data.toString("UTF-8");
            }
        } finally { c.disconnect(); }
    }

    private JSONObject query(JSONArray projects,LocalDate from,LocalDate through) throws JSONException {
        return new JSONObject().put("projectIds",projects)
                .put("startDate",TIME.format(from.atStartOfDay(device)))
                .put("endDate",TIME.format(through.plusDays(1).atStartOfDay(device).minusSeconds(1)));
    }

    private Inbox.Row parse(JSONObject task) {
        if("NOTE".equalsIgnoreCase(task.optString("kind"))) return null;
        String when=task.optString("startDate","");
        if (when.isEmpty() || "null".equals(when)) when=task.optString("dueDate","");
        try {
            LocalDate day=Inbox.date(when,device,task.optString("timeZone"),
                    task.optBoolean("isAllDay",task.optBoolean("allDay")),task.optBoolean("isFloating"));
            if(day==null || task.isNull("title") || task.isNull("id")) return null;
            return new Inbox.Row(day,task.optString("projectId"),task.optString("id"),task.optString("title"));
        } catch(java.time.DateTimeException invalid) { return null; }
    }

    List<Inbox.Row> open(LocalDate day) throws IOException,JSONException {
        // Pad the window for UTC conversions, then filter on the task's local calendar day.
        JSONObject body=query(new JSONArray().put("inbox"),day.minusDays(1),day.plusDays(1));
        JSONArray tasks=new JSONArray(post("task/undone",body));
        List<Inbox.Row> result=new ArrayList<>();
        for (int i=0;i<tasks.length();i++) {
            JSONObject task=tasks.getJSONObject(i);
            if(task.optInt("status",0)!=0) continue;
            Inbox.Row row=parse(task);
            if (row!=null && row.valid(day)) result.add(row);
        }
        return result;
    }

    Set<String> completed(LocalDate day,List<Inbox.Link> known,List<Inbox.Row> open) throws IOException,JSONException {
        Set<String> ids=new HashSet<>(), active=new HashSet<>();
        for(Inbox.Row row:open) active.add(row.key());
        for(Inbox.Link link:known)
            if (link.index>=0 && !active.contains(link.key()) && Inbox.inbox(link.project)) ids.add(link.project);
        Set<String> done=new HashSet<>();
        if (ids.isEmpty()) return done;
        JSONArray tasks=new JSONArray(post("task/completed",query(new JSONArray(ids),day.minusDays(7),day.plusDays(1))));
        for(int i=0;i<tasks.length();i++) {
            JSONObject task=tasks.getJSONObject(i);
            Inbox.Row row=parse(task);
            if(row!=null && row.valid(day) && task.optInt("status",2)==2) done.add(row.key());
        }
        return done;
    }

    void complete(Inbox.Row row) throws IOException {
        if(!row.valid(row.day)) throw new Failure(400);
        post("project/"+row.project+"/task/"+row.id+"/complete",null);
    }
}

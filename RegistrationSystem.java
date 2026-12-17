import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.*;
import java.util.regex.*;

public class RegistrationSystem {
    // Cloud deployments set these as environment variables.
    // Local defaults are only for testing on your own computer.
    static final String URL = env("DB_URL", "jdbc:mysql://localhost:3306/event_registration?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC");
    static final String USER = env("DB_USER", "root");
    static final String PASSWORD = env("DB_PASSWORD", "1234");
    static final int PORT = Integer.parseInt(env("PORT", "8080"));
    static final Path FRONTEND = Paths.get(env("FRONTEND_PATH", "/app/frontend/index.html"));

    static String env(String key, String fallback) {
        String value = System.getenv(key);
        return value == null || value.isBlank() ? fallback : value;
    }

    static Connection connect() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }

    static String jsonValue(String json, String key) {
        Pattern p = Pattern.compile("\\\"" + Pattern.quote(key) + "\\\"\\s*:\\s*\\\"((?:\\\\.|[^\\\"\\\\])*)\\\"");
        Matcher m = p.matcher(json);
        if (!m.find()) return null;
        return unescape(m.group(1));
    }

    static String unescape(String s) {
        StringBuilder b = new StringBuilder();
        for (int i=0;i<s.length();i++) {
            char c=s.charAt(i);
            if(c=='\\' && i+1<s.length()) {
                char n=s.charAt(++i);
                switch(n) {
                    case '"': b.append('"'); break;
                    case '\\': b.append('\\'); break;
                    case 'n': b.append('\n'); break;
                    case 'r': b.append('\r'); break;
                    case 't': b.append('\t'); break;
                    default: b.append(n);
                }
            } else b.append(c);
        }
        return b.toString();
    }

    static void send(HttpExchange ex, int status, String type, String body) throws IOException {
        byte[] bytes=body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, bytes.length);
        try(OutputStream os=ex.getResponseBody()) { os.write(bytes); }
    }

    static int count() throws SQLException {
        try(Connection c=connect(); Statement s=c.createStatement();
            ResultSet r=s.executeQuery("SELECT COUNT(*) FROM registrations")) {
            r.next(); return r.getInt(1);
        }
    }

    static void initialize() throws Exception {
        Class.forName("com.mysql.cj.jdbc.Driver");
        // The selected cloud database must already exist. Create only the app table.
        try(Connection c=connect(); Statement s=c.createStatement()) {
            s.executeUpdate("CREATE TABLE IF NOT EXISTS registrations ("+
                "id INT AUTO_INCREMENT PRIMARY KEY,"+
                "name VARCHAR(150) NOT NULL,"+
                "dept VARCHAR(50) NOT NULL,"+
                "event VARCHAR(150) NOT NULL,"+
                "gender VARCHAR(30) NOT NULL,"+
                "registered_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");
        }
        System.out.println("Database ready.");
    }

    static void home(HttpExchange ex) throws IOException {
        if(!Files.exists(FRONTEND)) {
            send(ex, 500, "text/plain; charset=UTF-8", "Frontend file not found."); return;
        }
        send(ex, 200, "text/html; charset=UTF-8", Files.readString(FRONTEND, StandardCharsets.UTF_8));
    }

    static void register(HttpExchange ex) throws IOException {
        if(!ex.getRequestMethod().equals("POST")) {
            send(ex,405,"application/json; charset=UTF-8","{\"message\":\"Method not allowed\"}"); return;
        }
        try {
            String body=new String(ex.getRequestBody().readAllBytes(),StandardCharsets.UTF_8);
            String name=jsonValue(body,"name"), dept=jsonValue(body,"dept"), event=jsonValue(body,"event"), gender=jsonValue(body,"gender");
            if(name==null||dept==null||event==null||gender==null||name.trim().isEmpty()||event.trim().isEmpty()) {
                send(ex,400,"application/json; charset=UTF-8","{\"message\":\"Please fill all fields\"}"); return;
            }
            String[] departments={"CSE","EEE","ECE","AI&DS","MECH","CIVIL","AI&ML","IT"};
            String[] genders={"Male","Female","Others"};
            boolean validDept=false, validGender=false;
            for(String d:departments) if(d.equals(dept)) validDept=true;
            for(String g:genders) if(g.equals(gender)) validGender=true;
            if(!validDept||!validGender||event.trim().length()>150||name.trim().length()>150) {
                send(ex,400,"application/json; charset=UTF-8","{\"message\":\"Invalid information\"}"); return;
            }
            try(Connection c=connect(); PreparedStatement p=c.prepareStatement(
                "INSERT INTO registrations(name,dept,event,gender) VALUES(?,?,?,?)")) {
                p.setString(1,name.trim()); p.setString(2,dept); p.setString(3,event.trim()); p.setString(4,gender); p.executeUpdate();
            }
            int total=count();
            send(ex,200,"application/json; charset=UTF-8","{\"message\":\"Registration successful\",\"totalCount\":"+total+"}");
        } catch(Exception e) {
            e.printStackTrace();
            send(ex,500,"application/json; charset=UTF-8","{\"message\":\"Registration failed. Please try again later.\"}");
        }
    }

    static void countEndpoint(HttpExchange ex) throws IOException {
        try {
            if(!ex.getRequestMethod().equals("GET")) { send(ex,405,"application/json; charset=UTF-8","{\"message\":\"Method not allowed\"}"); return; }
            send(ex,200,"application/json; charset=UTF-8","{\"totalCount\":"+count()+"}");
        } catch(Exception e) {
            e.printStackTrace(); send(ex,500,"application/json; charset=UTF-8","{\"message\":\"Count error\"}");
        }
    }

    public static void main(String[] args) throws Exception {
        initialize();
        HttpServer server=HttpServer.create(new InetSocketAddress("0.0.0.0", PORT), 0);
        server.createContext("/", ex -> {
            String path=ex.getRequestURI().getPath();
            if(path.equals("/")||path.equals("/index.html")) home(ex);
            else send(ex,404,"text/plain; charset=UTF-8","Not found");
        });
        server.createContext("/register", RegistrationSystem::register);
        server.createContext("/count", RegistrationSystem::countEndpoint);
        server.start();
        System.out.println("Server started on port " + PORT);
    }
}

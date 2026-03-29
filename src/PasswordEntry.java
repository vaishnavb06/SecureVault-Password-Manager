import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class PasswordEntry implements Serializable {
    private static final long serialVersionUID = 1L;

    private String site;
    private String username;
    private String password;
    private String notes;
    private String createdAt;

    public PasswordEntry(String site, String username, String password, String notes) {
        this.site = site;
        this.username = username;
        this.password = password;
        this.notes = notes;
        this.createdAt = LocalDateTime.now()
            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
    }

    public String getSite()     { return site; }
    public String getUsername() { return username; }
    public String getPassword() { return password; }
    public String getNotes()    { return notes; }
    public String getCreatedAt(){ return createdAt; }

    public void setSite(String site)         { this.site = site; }
    public void setUsername(String username) { this.username = username; }
    public void setPassword(String password) { this.password = password; }
    public void setNotes(String notes)       { this.notes = notes; }

    @Override
    public String toString() {
        return site + " | " + username;
    }
}

import javax.crypto.*;
import javax.crypto.spec.*;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.security.spec.*;
import java.util.*;

public class PasswordStore {
    private static final String DATA_FILE  = "data/vault.enc";
    private static final String ALGORITHM  = "AES/CBC/PKCS5Padding";
    private static final int    ITERATIONS = 65536;
    private static final int    KEY_LENGTH = 256;

    private final SecretKey secretKey;
    private List<PasswordEntry> entries;

    public PasswordStore(String masterPassword) throws Exception {
        this.secretKey = deriveKey(masterPassword);
        this.entries   = load();
    }

    // ── Key Derivation ────────────────────────────────────────────────────────

    private SecretKey deriveKey(String password) throws Exception {
        // Use a fixed salt derived from the app name (production apps should store the salt)
        byte[] salt = "PasswordManagerSalt2024".getBytes();
        SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        KeySpec spec = new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH);
        SecretKey tmp = factory.generateSecret(spec);
        return new SecretKeySpec(tmp.getEncoded(), "AES");
    }

    // ── Encryption / Decryption ───────────────────────────────────────────────

    private byte[] encrypt(byte[] data) throws Exception {
        Cipher cipher = Cipher.getInstance(ALGORITHM);
        byte[] iv = new byte[16];
        new SecureRandom().nextBytes(iv);
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, new IvParameterSpec(iv));
        byte[] encrypted = cipher.doFinal(data);
        // Prepend IV to ciphertext
        byte[] result = new byte[iv.length + encrypted.length];
        System.arraycopy(iv, 0, result, 0, iv.length);
        System.arraycopy(encrypted, 0, result, iv.length, encrypted.length);
        return result;
    }

    private byte[] decrypt(byte[] data) throws Exception {
        byte[] iv        = Arrays.copyOfRange(data, 0, 16);
        byte[] encrypted = Arrays.copyOfRange(data, 16, data.length);
        Cipher cipher    = Cipher.getInstance(ALGORITHM);
        cipher.init(Cipher.DECRYPT_MODE, secretKey, new IvParameterSpec(iv));
        return cipher.doFinal(encrypted);
    }

    // ── Persistence ───────────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    private List<PasswordEntry> load() throws Exception {
        Path path = Paths.get(DATA_FILE);
        if (!Files.exists(path)) return new ArrayList<>();
        byte[] fileBytes = Files.readAllBytes(path);
        byte[] decrypted = decrypt(fileBytes);
        try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(decrypted))) {
            return (List<PasswordEntry>) ois.readObject();
        }
    }

    public void save() throws Exception {
        Files.createDirectories(Paths.get("data"));
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ObjectOutputStream oos = new ObjectOutputStream(baos)) {
            oos.writeObject(entries);
        }
        byte[] encrypted = encrypt(baos.toByteArray());
        Files.write(Paths.get(DATA_FILE), encrypted);
    }

    // ── CRUD ──────────────────────────────────────────────────────────────────

    public void addEntry(PasswordEntry entry) throws Exception {
        entries.add(entry);
        save();
    }

    public void deleteEntry(int index) throws Exception {
        entries.remove(index);
        save();
    }

    public void updateEntry(int index, PasswordEntry updated) throws Exception {
        entries.set(index, updated);
        save();
    }

    public List<PasswordEntry> getAll() {
        return Collections.unmodifiableList(entries);
    }

    public List<PasswordEntry> search(String query) {
        String q = query.toLowerCase();
        return entries.stream()
            .filter(e -> e.getSite().toLowerCase().contains(q)
                      || e.getUsername().toLowerCase().contains(q)
                      || e.getNotes().toLowerCase().contains(q))
            .toList();
    }

    public int size() { return entries.size(); }
}

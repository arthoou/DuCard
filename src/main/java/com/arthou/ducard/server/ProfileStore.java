package com.arthou.ducard.server;

import com.arthou.ducard.data.JsonData;
import com.arthou.ducard.data.Profile;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** One serial disk queue, immutable snapshots, atomic replacement, and an explicit shutdown barrier. */
public final class ProfileStore implements AutoCloseable {
    private final Path directory;
    private final Map<UUID,Profile> cache = new HashMap<>();
    private final ExecutorService disk = Executors.newSingleThreadExecutor(r -> new Thread(r,"DuCard-store"));
    public ProfileStore(Path directory) { this.directory=directory; }
    public void loadAll() {
        try {
            Files.createDirectories(directory);
            try (var files = Files.list(directory)) {
                for (var p : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                    UUID id = UUID.fromString(p.getFileName().toString().replace(".json",""));
                    Profile profile = JsonData.JSON.fromJson(Files.readString(p),Profile.class);
                    if (profile == null || profile.fields == null || profile.visible == null || profile.published == null || profile.publishedVisible == null || profile.stage < 0 || profile.stage > Profile.COMPLETE_STAGE)
                        throw new IllegalStateException("Invalid DuCard profile " + id);
                    profile.uuid = id.toString(); cache.put(id,profile);
                }
            }
        } catch(Exception ex) { throw new IllegalStateException("DuCard cannot safely load profiles",ex); }
    }
    public Profile get(UUID id) { return cache.computeIfAbsent(id, k -> {var p=new Profile();p.uuid=k.toString();return p;}); }
    public void save(Profile p) {
        String snapshot = JsonData.JSON.toJson(p); UUID id = UUID.fromString(p.uuid);
        disk.execute(() -> {
            try {
                Path tmp = directory.resolve(id + ".tmp"); Files.writeString(tmp,snapshot);
                try { Files.move(tmp,directory.resolve(id+".json"), StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING); }
                catch(AtomicMoveNotSupportedException ex) { Files.move(tmp,directory.resolve(id+".json"),StandardCopyOption.REPLACE_EXISTING); }
            } catch(Exception ex) { System.getLogger("DuCard").log(System.Logger.Level.ERROR,"Could not save DuCard profile "+id,ex); }
        });
    }
    public void close() {
        disk.shutdown();
        try { if (!disk.awaitTermination(30,TimeUnit.SECONDS)) System.getLogger("DuCard").log(System.Logger.Level.ERROR,"DuCard profile writes did not finish"); }
        catch(InterruptedException ex) { Thread.currentThread().interrupt(); }
    }
}

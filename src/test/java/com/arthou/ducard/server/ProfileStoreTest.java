package com.arthou.ducard.server;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class ProfileStoreTest {
    @TempDir Path directory;
    @Test void completedWritesSurviveRestartWithDraftAndPublishedDataSeparated() throws Exception {
        UUID id=UUID.randomUUID();
        try(var store=new ProfileStore(directory)) {
            store.loadAll();var p=store.get(id);p.fields.put("name","Published name");p.publish();
            p.fields.put("name","Unconfirmed edit");p.spoken="pt_br";p.subtitles="de_de";p.stage=7;store.save(p);
        }
        try(var reloaded=new ProfileStore(directory)) {
            reloaded.loadAll();var p=reloaded.get(id);
            assertEquals(7,p.stage);assertEquals("pt_br",p.spoken);assertEquals("de_de",p.subtitles);
            assertEquals("Unconfirmed edit",p.fields.get("name"));assertEquals("Published name",p.copy(true).fields.get("name"));
        }
        try(var files=Files.list(directory)){assertEquals(1,files.count());}
    }
    @Test void brokenProfilesArePreservedAndFailLoadingRatherThanResettingProgress() throws Exception {
        Path file=directory.resolve(UUID.randomUUID()+".json");Files.writeString(file,"broken json");
        try(var store=new ProfileStore(directory)) {assertThrows(IllegalStateException.class,store::loadAll);}
        assertEquals("broken json",Files.readString(file));
    }
}

package com.arthou.ducard.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

/** Shared persistence/transport JSON with no Minecraft or client linkage. */
public final class JsonData {
    private JsonData() {}
    public static final Gson JSON=new GsonBuilder().setPrettyPrinting().create();
}

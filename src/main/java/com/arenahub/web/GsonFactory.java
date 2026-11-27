package com.arenahub.web;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializer;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

final class GsonFactory {

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private static final Gson INSTANCE = new GsonBuilder()
            .registerTypeAdapter(LocalDateTime.class,
                    (JsonSerializer<LocalDateTime>) (src, type, ctx) -> new JsonPrimitive(FORMAT.format(src)))
            .registerTypeAdapter(LocalDateTime.class,
                    (JsonDeserializer<LocalDateTime>) (json, type, ctx) -> {
                        try {
                            return LocalDateTime.parse(json.getAsString(), FORMAT);
                        } catch (DateTimeParseException e) {
                            throw new com.google.gson.JsonParseException("Fecha con formato inválido (use yyyy-MM-ddTHH:mm)");
                        }
                    })
            .create();

    private GsonFactory() { }

    static Gson gson() {
        return INSTANCE;
    }
}

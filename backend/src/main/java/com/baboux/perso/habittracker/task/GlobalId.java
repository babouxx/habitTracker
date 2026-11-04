package com.baboux.perso.habittracker.task;

import com.baboux.perso.habittracker.common.NotFoundException;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Id GraphQL opaque (plan §4.2) : Base64 URL de {@code "Type:pk"}. Ce n'est pas un secret, seulement une
 * façon de ne pas exposer la PK ; l'isolation entre utilisateurs reste vérifiée à chaque accès.
 */
public final class GlobalId {

    private GlobalId() {
    }

    public static String encode(String type, Long id) {
        byte[] raw = (type + ":" + id).getBytes(StandardCharsets.UTF_8);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
    }

    /** Un id illisible ou d'un autre type désigne simplement une ressource qui n'existe pas. */
    public static Long decode(String type, String id) {
        try {
            String raw = new String(Base64.getUrlDecoder().decode(id), StandardCharsets.UTF_8);
            String prefix = type + ":";
            if (!raw.startsWith(prefix)) {
                throw new NotFoundException();
            }
            return Long.valueOf(raw.substring(prefix.length()));
        } catch (IllegalArgumentException e) {
            throw new NotFoundException();
        }
    }
}

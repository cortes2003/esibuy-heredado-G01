
package com.esibuy.esibuy_backend.dto;

public final class DniProtegido {

    private DniProtegido() {
    }

    public static String enmascarar(String dni) {
        if (dni == null || dni.isBlank()) {
            return dni;
        }

        int visibles = Math.min(3, dni.length() - 1);

        return "*".repeat(dni.length() - visibles)
                + dni.substring(dni.length() - visibles);
    }
}

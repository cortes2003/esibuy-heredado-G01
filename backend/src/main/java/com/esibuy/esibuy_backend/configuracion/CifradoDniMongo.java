
package com.esibuy.esibuy_backend.configuracion;

import org.bson.Document;
import org.springframework.data.mongodb.core.mapping.event.AbstractMongoEventListener;
import org.springframework.data.mongodb.core.mapping.event.AfterConvertEvent;
import org.springframework.data.mongodb.core.mapping.event.BeforeSaveEvent;
import org.springframework.stereotype.Component;

import com.esibuy.esibuy_backend.modelo.PerfilUsuario;
import com.esibuy.esibuy_backend.modelo.Usuario;
import com.esibuy.esibuy_backend.servicio.CifradorDni;

@Component
public class CifradoDniMongo
        extends AbstractMongoEventListener<Usuario> {

    private final CifradorDni cifradorDni;

    public CifradoDniMongo(CifradorDni cifradorDni) {
        this.cifradorDni = cifradorDni;
    }

    @Override
    public void onBeforeSave(BeforeSaveEvent<Usuario> evento) {
        Usuario usuario = evento.getSource();
        Document documento = evento.getDocument();

        if (documento == null || usuario.getPerfil() == null) {
            return;
        }

        Document perfil = documento.get("perfil", Document.class);

        if (perfil == null) {
            return;
        }

        String dni = perfil.getString("dni");

        if (dni == null || dni.isBlank()) {
            return;
        }

        if (!cifradorDni.estaCifrado(dni)) {
            String cifrado = cifradorDni.cifrar(
                    dni, usuario.getEmail());

            perfil.put("dni", cifrado);
        }
    }

    @Override
    public void onAfterConvert(AfterConvertEvent<Usuario> evento) {
        Usuario usuario = evento.getSource();
        PerfilUsuario perfil = usuario.getPerfil();

        if (perfil == null) {
            return;
        }

        String dni = perfil.getDni();

        if (cifradorDni.estaCifrado(dni)) {
            String descifrado = cifradorDni.descifrar(
                    dni, usuario.getEmail());

            perfil.establecerDniDescifrado(descifrado);
        }
    }
}

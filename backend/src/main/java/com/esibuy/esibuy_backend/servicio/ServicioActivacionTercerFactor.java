package com.esibuy.esibuy_backend.servicio;

import java.time.Clock;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.esibuy.esibuy_backend.seguridad.GestorActivacionTercerFactor;

/*
 * Codigo por correo para CONFIRMAR UN CAMBIO EN LA CUENTA (activar o desactivar el 3FA, o configurarlo de forma forzada antes de dar
 * sesion, HU-14). Es el mismo mecanismo que el del login (ServicioTercerFactor: seis cifras, hash en la sesion, 10 minutos, un
 * solo uso, 5 intentos, 3 reenvios con un minuto de espera) pero con su propio desafio de sesion
 * (GestorActivacionTercerFactor), asi que un codigo pedido para activar nunca vale como paso del login, y con un correo que explica
 * que es para confirmar un cambio. Tests: ServicioActivacionTercerFactorTest (CP-3FA-100 a CP-3FA-102).
 */
@Service
public class ServicioActivacionTercerFactor extends ServicioTercerFactor {

    public ServicioActivacionTercerFactor(GestorActivacionTercerFactor gestor, GeneradorCodigoTercerFactor generador,
            NotificadorCorreo notificador, PlantillasCorreo plantillas, AuditoriaSeguridad auditoria, Clock reloj,
            @Value("${esibuy.tercerfactor.espera-reenvio}") Duration esperaReenvio,
            @Value("${esibuy.tercerfactor.max-reenvios}") int maxReenvios) {
        super(gestor, generador, notificador, plantillas::codigoTercerFactorCuenta, auditoria, reloj,
                new PoliticaReenvio(esperaReenvio, maxReenvios));
    }
}

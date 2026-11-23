package com.esibuy.esibuy_backend.controlador;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.esibuy.esibuy_backend.dto.CategoriasFavoritasDTO;
import com.esibuy.esibuy_backend.seguridad.ConfiguracionSeguridad;
import com.esibuy.esibuy_backend.servicio.ServicioCategoriasFavoritas;

/** T4.2, CP-FAV-02: contrato HTTP, identidad de sesion, validacion y seguridad existente. */
@WebMvcTest(ControladorCategoriasFavoritas.class)
@Import(ConfiguracionSeguridad.class)
class ControladorCategoriasFavoritasTest {

    private static final String RUTA = "/api/cliente/categorias-favoritas";
    private static final String USUARIO = "64b7f0c2a1b2c3d4e5f60001";
    private static final String OTRO_USUARIO = "64b7f0c2a1b2c3d4e5f60002";
    private static final String CATEGORIA = "64b7f0c2a1b2c3d4e5f60718";
    private static final String CUERPO = "{\"categoriasFavoritas\":[\"" + CATEGORIA + "\"]}";

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private ServicioCategoriasFavoritas servicio;

    @ParameterizedTest
    @ValueSource(strings = {"CLIENTE", "PREMIUM"})
    void cpFav02_getClienteOPremium_devuelveSuSeleccion(String rol) throws Exception {
        when(servicio.obtener(USUARIO)).thenReturn(new CategoriasFavoritasDTO(List.of(CATEGORIA)));

        mvc.perform(get(RUTA).with(user(USUARIO).roles(rol)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.categoriasFavoritas[0]").value(CATEGORIA))
                .andExpect(jsonPath("$.email").doesNotExist()).andExpect(jsonPath("$.password").doesNotExist());

        verify(servicio).obtener(USUARIO);
    }

    @Test
    void cpFav02_getSinSesion_devuelve401() throws Exception {
        mvc.perform(get(RUTA)).andExpect(status().isUnauthorized());
        verifyNoInteractions(servicio);
    }

    @Test
    void cpFav02_putSinSesionConCsrf_devuelve401() throws Exception {
        mvc.perform(put(RUTA).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(servicio);
    }

    @ParameterizedTest
    @ValueSource(strings = {"VENDEDOR", "ADMIN"})
    void cpFav02_otrosRoles_noPuedenConsultarNiGuardar(String rol) throws Exception {
        mvc.perform(get(RUTA).with(user(USUARIO).roles(rol))).andExpect(status().isForbidden());
        mvc.perform(put(RUTA).with(user(USUARIO).roles(rol)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(CUERPO)).andExpect(status().isForbidden());
        verifyNoInteractions(servicio);
    }

    @ParameterizedTest
    @ValueSource(strings = {"CLIENTE", "PREMIUM"})
    void cpFav02_putValido_devuelveLaSeleccionGuardada(String rol) throws Exception {
        when(servicio.actualizar(USUARIO, List.of(CATEGORIA))).thenReturn(new CategoriasFavoritasDTO(List.of(CATEGORIA)));

        mvc.perform(put(RUTA).with(user(USUARIO).roles(rol)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isOk()).andExpect(jsonPath("$.categoriasFavoritas[0]").value(CATEGORIA));

        verify(servicio).actualizar(USUARIO, List.of(CATEGORIA));
    }

    @Test
    void cpFav02_putSinCsrf_devuelve403SinModificar() throws Exception {
        mvc.perform(put(RUTA).with(user(USUARIO).roles("CLIENTE"))
                .contentType(MediaType.APPLICATION_JSON).content(CUERPO)).andExpect(status().isForbidden());
        verifyNoInteractions(servicio);
    }

    @Test
    void cpFav02_putConCsrfIncorrecto_devuelve403SinModificar() throws Exception {
        mvc.perform(put(RUTA).with(user(USUARIO).roles("CLIENTE")).with(csrf().useInvalidToken())
                .contentType(MediaType.APPLICATION_JSON).content(CUERPO)).andExpect(status().isForbidden());
        verifyNoInteractions(servicio);
    }

    @Test
    void cpFav02_putVacio_permiteQuitarTodasLasFavoritas() throws Exception {
        when(servicio.actualizar(USUARIO, List.of())).thenReturn(new CategoriasFavoritasDTO(List.of()));

        mvc.perform(put(RUTA).with(user(USUARIO).roles("CLIENTE")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"categoriasFavoritas\":[]}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.categoriasFavoritas").isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "null", "{", "{\"categoriasFavoritas\":null}",
            "{\"categoriasFavoritas\":\"categoria\"}", "{\"categoriasFavoritas\":[null]}",
            "{\"categoriasFavoritas\":[\"invalido\"]}", "{\"categoriasFavoritas\":[{\"$ne\":null}]}",
            "{\"categoriasFavoritas\":[7]}"})
    void cpFav02_cuerpoInvalido_devuelve400SinLlamarAlServicio(String cuerpo) throws Exception {
        mvc.perform(put(RUTA).with(user(USUARIO).roles("CLIENTE")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo)).andExpect(status().isBadRequest());
        verifyNoInteractions(servicio);
    }

    @ParameterizedTest
    @ValueSource(strings = {"idUsuario", "email", "rol"})
    void cpFav02_camposAjenosALaSeleccion_seRechazan(String campo) throws Exception {
        String cuerpo = "{\"categoriasFavoritas\":[],\"" + campo + "\":\"" + OTRO_USUARIO + "\"}";

        mvc.perform(put(RUTA).with(user(USUARIO).roles("CLIENTE")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo)).andExpect(status().isBadRequest());
        verifyNoInteractions(servicio);
    }

    @Test
    void cpFav02_unParametroDeOtroUsuario_noCambiaLaIdentidadDeLaSesion() throws Exception {
        when(servicio.obtener(USUARIO)).thenReturn(new CategoriasFavoritasDTO(List.of()));

        mvc.perform(get(RUTA).with(user(USUARIO).roles("CLIENTE")).param("idUsuario", OTRO_USUARIO))
                .andExpect(status().isOk());

        verify(servicio).obtener(USUARIO);
    }

    @Test
    void cpFav02_noExisteUnaRutaParaConsultarOtroUsuario() throws Exception {
        mvc.perform(get(RUTA + "/" + OTRO_USUARIO).with(user(USUARIO).roles("CLIENTE")))
                .andExpect(status().isNotFound());
        verifyNoInteractions(servicio);
    }
}

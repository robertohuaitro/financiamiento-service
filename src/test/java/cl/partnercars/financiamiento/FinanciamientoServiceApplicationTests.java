package cl.partnercars.financiamiento;

import cl.partnercars.financiamiento.evento.PublicadorEventos;
import cl.partnercars.financiamiento.evento.SolicitudCreadaEvento;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class FinanciamientoServiceApplicationTests {

    private static final String AUTHORIZATION = "Authorization";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private PublicadorEventos publicadorEventos;

    @Test
    void listarEntidadesNoRequiereToken() throws Exception {
        mockMvc.perform(get("/entidades-financieras"))
                .andExpect(status().isOk());
    }

    @Test
    void crearSolicitudEsPublicoYPartePendiente() throws Exception {
        long idEntidad = crearEntidad("Banco Público", 60);
        mockMvc.perform(post("/solicitudes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoSolicitud(idEntidad, 48)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.entidadFinanciera.id").value(idEntidad));
    }

    @Test
    void listarSolicitudesSinTokenResponde401() throws Exception {
        mockMvc.perform(get("/solicitudes"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listarSolicitudesConRolUserResponde403() throws Exception {
        mockMvc.perform(get("/solicitudes").header(AUTHORIZATION, TokenPruebas.usuario()))
                .andExpect(status().isForbidden());
    }

    @Test
    void cuotasSobreElPlazoMaximoResponde400() throws Exception {
        long idEntidad = crearEntidad("Banco Corto Plazo", 24);
        mockMvc.perform(post("/solicitudes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoSolicitud(idEntidad, 36)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("Banco Corto Plazo permite como máximo 24 cuotas"));
    }

    @Test
    void rutConFormatoInvalidoResponde400() throws Exception {
        long idEntidad = crearEntidad("Banco Validador", 60);
        mockMvc.perform(post("/solicitudes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoSolicitud(idEntidad, 48).replace("12345678-K", "123")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles.rutCliente").exists());
    }

    @Test
    void cicloDeVidaCompletoDeUnaSolicitud() throws Exception {
        long idEntidad = crearEntidad("Banco Ciclo", 60);
        long idSolicitud = crearSolicitud(idEntidad);

        mockMvc.perform(put("/solicitudes/" + idSolicitud)
                        .header(AUTHORIZATION, TokenPruebas.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoSolicitud(idEntidad, 36)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cuotas").value(36));

        cambiarEstado(idSolicitud, "APROBADA")
                .andExpect(status().isConflict());

        cambiarEstado(idSolicitud, "EN_EVALUACION")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_EVALUACION"));

        mockMvc.perform(put("/solicitudes/" + idSolicitud)
                        .header(AUTHORIZATION, TokenPruebas.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoSolicitud(idEntidad, 24)))
                .andExpect(status().isConflict());

        cambiarEstado(idSolicitud, "APROBADA")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("APROBADA"));

        cambiarEstado(idSolicitud, "RECHAZADA")
                .andExpect(status().isConflict());

        mockMvc.perform(delete("/solicitudes/" + idSolicitud).header(AUTHORIZATION, TokenPruebas.admin()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/solicitudes/" + idSolicitud).header(AUTHORIZATION, TokenPruebas.admin()))
                .andExpect(status().isNotFound());
    }

    @Test
    void eliminarEntidadConSolicitudesResponde409() throws Exception {
        long idEntidad = crearEntidad("Banco Con Solicitudes", 60);
        crearSolicitud(idEntidad);

        mockMvc.perform(delete("/entidades-financieras/" + idEntidad).header(AUTHORIZATION, TokenPruebas.admin()))
                .andExpect(status().isConflict());
    }

    @Test
    void crudCompletoDeEntidadFinanciera() throws Exception {
        long idEntidad = crearEntidad("Banco Temporal", 48);

        mockMvc.perform(put("/entidades-financieras/" + idEntidad)
                        .header(AUTHORIZATION, TokenPruebas.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Banco Temporal\",\"tasaAnual\":10.9,\"plazoMaximoMeses\":72}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plazoMaximoMeses").value(72));

        mockMvc.perform(delete("/entidades-financieras/" + idEntidad).header(AUTHORIZATION, TokenPruebas.admin()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/entidades-financieras/" + idEntidad))
                .andExpect(status().isNotFound());
    }

    @Test
    void crearSolicitudPublicaElEventoDespuesDelCommit() throws Exception {
        long idEntidad = crearEntidad("Banco Eventos", 60);
        long idSolicitud = crearSolicitud(idEntidad);

        verify(publicadorEventos).publicar(argThat(evento ->
                SolicitudCreadaEvento.TIPO.equals(evento.evento())
                        && evento.idSolicitud() == idSolicitud
                        && evento.entidadFinancieraId() == idEntidad
                        && evento.vehiculoId() == 1L
                        && evento.pie() == 4000000L
                        && evento.cuotas() == 48
                        && evento.fecha() != null));
    }

    @Test
    void solicitudRechazadaPorValidacionNoPublicaEvento() throws Exception {
        long idEntidad = crearEntidad("Banco Sin Eventos", 24);
        mockMvc.perform(post("/solicitudes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoSolicitud(idEntidad, 36)))
                .andExpect(status().isBadRequest());

        verify(publicadorEventos, never()).publicar(any());
    }

    private long crearEntidad(String nombre, int plazoMaximo) throws Exception {
        String respuesta = mockMvc.perform(post("/entidades-financieras")
                        .header(AUTHORIZATION, TokenPruebas.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"" + nombre + "\",\"tasaAnual\":12.5,\"plazoMaximoMeses\":" + plazoMaximo + "}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(respuesta).get("id").asLong();
    }

    private long crearSolicitud(long idEntidad) throws Exception {
        String respuesta = mockMvc.perform(post("/solicitudes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoSolicitud(idEntidad, 48)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(respuesta).get("id").asLong();
    }

    private ResultActions cambiarEstado(long idSolicitud, String estado) throws Exception {
        return mockMvc.perform(patch("/solicitudes/" + idSolicitud + "/estado")
                .header(AUTHORIZATION, TokenPruebas.admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"estado\":\"" + estado + "\"}"));
    }

    private String cuerpoSolicitud(long idEntidad, int cuotas) {
        return "{\"entidadFinancieraId\":" + idEntidad + ",\"vehiculoId\":1,\"rutCliente\":\"12345678-K\","
                + "\"nombreCliente\":\"Ana Pérez\",\"emailCliente\":\"ana@mail.cl\",\"montoSolicitado\":10000000,"
                + "\"pie\":4000000,\"cuotas\":" + cuotas + "}";
    }
}

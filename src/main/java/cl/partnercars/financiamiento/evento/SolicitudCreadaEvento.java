package cl.partnercars.financiamiento.evento;

import cl.partnercars.financiamiento.model.SolicitudFinanciamiento;

import java.time.LocalDateTime;

public record SolicitudCreadaEvento(
        String evento,
        Long idSolicitud,
        Long vehiculoId,
        Long entidadFinancieraId,
        Long montoSolicitado,
        Long pie,
        Integer cuotas,
        LocalDateTime fecha) {

    public static final String TIPO = "SOLICITUD_CREADA";

    public static SolicitudCreadaEvento desde(SolicitudFinanciamiento solicitud) {
        return new SolicitudCreadaEvento(
                TIPO,
                solicitud.getId(),
                solicitud.getVehiculoId(),
                solicitud.getEntidadFinanciera().getId(),
                solicitud.getMontoSolicitado(),
                solicitud.getPie(),
                solicitud.getCuotas(),
                solicitud.getFechaCreacion());
    }
}

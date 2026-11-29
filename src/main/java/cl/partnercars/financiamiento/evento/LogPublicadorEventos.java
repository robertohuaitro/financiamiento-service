package cl.partnercars.financiamiento.evento;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Log4j2
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.sqs.enabled", havingValue = "false", matchIfMissing = true)
public class LogPublicadorEventos implements PublicadorEventos {

    private final ObjectMapper objectMapper;

    @Override
    public void publicar(SolicitudCreadaEvento evento) {
        try {
            log.info("Cola desactivada, el evento queda en el log: {}", objectMapper.writeValueAsString(evento));
        } catch (JsonProcessingException e) {
            log.warn("No se pudo serializar el evento de la solicitud {}", evento.idSolicitud());
        }
    }
}

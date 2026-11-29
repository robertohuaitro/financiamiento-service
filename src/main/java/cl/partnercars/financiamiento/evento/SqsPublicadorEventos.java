package cl.partnercars.financiamiento.evento;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;

@Log4j2
@Component
@ConditionalOnProperty(name = "app.sqs.enabled", havingValue = "true")
public class SqsPublicadorEventos implements PublicadorEventos {

    private final SqsClient sqsClient;
    private final ObjectMapper objectMapper;
    private final String urlCola;

    public SqsPublicadorEventos(SqsClient sqsClient, ObjectMapper objectMapper,
                                @Value("${app.sqs.queue-url}") String urlCola) {
        this.sqsClient = sqsClient;
        this.objectMapper = objectMapper;
        this.urlCola = urlCola;
    }

    @Override
    public void publicar(SolicitudCreadaEvento evento) {
        try {
            String cuerpo = objectMapper.writeValueAsString(evento);
            String idMensaje = sqsClient.sendMessage(SendMessageRequest.builder()
                    .queueUrl(urlCola)
                    .messageBody(cuerpo)
                    .build()).messageId();
            log.info("Solicitud {} publicada en SQS como el mensaje {}", evento.idSolicitud(), idMensaje);
        } catch (JsonProcessingException | SdkException e) {
            log.error("No se pudo publicar la solicitud {} en SQS: {}", evento.idSolicitud(), e.getMessage());
        }
    }
}

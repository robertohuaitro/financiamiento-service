package cl.partnercars.financiamiento.evento;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;
import software.amazon.awssdk.services.sqs.model.SendMessageResponse;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SqsPublicadorEventosTest {

    private static final String URL_COLA = "https://sqs.us-east-1.amazonaws.com/123456789012/partnercars-solicitudes";

    private final SqsClient sqsClient = mock(SqsClient.class);
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private final SqsPublicadorEventos publicador = new SqsPublicadorEventos(sqsClient, objectMapper, URL_COLA);
    private final SolicitudCreadaEvento evento = new SolicitudCreadaEvento(SolicitudCreadaEvento.TIPO, 15L, 3L, 1L,
            12000000L, 3000000L, 36, LocalDateTime.of(2026, 11, 20, 10, 15));

    @Test
    void publicaElEventoComoJsonEnLaCola() throws Exception {
        when(sqsClient.sendMessage(any(SendMessageRequest.class)))
                .thenReturn(SendMessageResponse.builder().messageId("mensaje-1").build());

        publicador.publicar(evento);

        ArgumentCaptor<SendMessageRequest> enviado = ArgumentCaptor.forClass(SendMessageRequest.class);
        verify(sqsClient).sendMessage(enviado.capture());
        assertThat(enviado.getValue().queueUrl()).isEqualTo(URL_COLA);
        JsonNode cuerpo = objectMapper.readTree(enviado.getValue().messageBody());
        assertThat(cuerpo.get("evento").asText()).isEqualTo("SOLICITUD_CREADA");
        assertThat(cuerpo.get("idSolicitud").asLong()).isEqualTo(15L);
        assertThat(cuerpo.get("vehiculoId").asLong()).isEqualTo(3L);
        assertThat(cuerpo.get("pie").asLong()).isEqualTo(3000000L);
        assertThat(cuerpo.get("fecha").asText()).isEqualTo("2026-11-20T10:15:00");
    }

    @Test
    void siSqsFallaElErrorNoLlegaAlCliente() {
        when(sqsClient.sendMessage(any(SendMessageRequest.class)))
                .thenThrow(SdkClientException.create("Sin conexión con SQS"));

        assertThatCode(() -> publicador.publicar(evento)).doesNotThrowAnyException();
    }
}

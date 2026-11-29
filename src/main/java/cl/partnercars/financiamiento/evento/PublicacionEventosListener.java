package cl.partnercars.financiamiento.evento;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class PublicacionEventosListener {

    private final PublicadorEventos publicadorEventos;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void alCrearSolicitud(SolicitudCreadaEvento evento) {
        publicadorEventos.publicar(evento);
    }
}

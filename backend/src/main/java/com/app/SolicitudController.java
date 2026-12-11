package com.app;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/solicitudes")
@CrossOrigin(origins = "*")
public class SolicitudController {

    private final SolicitudRepository repository;
    private final RestClient restClient;

    @Value("${worker.url}")
    private String workerUrl;

    @Value("${worker.secret}")
    private String workerSecret;

    public SolicitudController(SolicitudRepository repository) {
        this.repository = repository;
        this.restClient = RestClient.create();
    }

    @GetMapping
    public List<Solicitud> listar() {
        return repository.findAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Solicitud crear(@RequestBody Solicitud solicitud) {
        Solicitud guardada = repository.save(solicitud);
        notificarPorCorreo(guardada);
        return guardada;
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id) {
        repository.deleteById(id);
    }

    private void notificarPorCorreo(Solicitud s) {
        try {
            Map<String, String> payload = Map.of(
                "to", s.getEmail(),
                "subject", "Solicitud #" + s.getId() + " recibida: " + s.getTitulo(),
                "html", "<h2>Solicitud Registrada</h2>"
                    + "<p><strong>Título:</strong> " + escapeHtml(s.getTitulo()) + "</p>"
                    + "<p><strong>Descripción:</strong> " + escapeHtml(s.getDescripcion()) + "</p>"
                    + "<p><strong>Fecha:</strong> " + s.getFechaCreacion() + "</p>"
            );
            restClient.post()
                .uri(workerUrl)
                .header("X-Worker-Secret", workerSecret)
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .toBodilessEntity();
        } catch (Exception e) {
            System.err.println("Error enviando notificación al Worker: " + e.getMessage());
        }
    }

    private String escapeHtml(String value) {
        if (value == null) return "";
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;");
    }
}

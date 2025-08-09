package tech.pedronhamirre.fileapi.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.time.LocalDateTime;

@Component
public class KeepAliveTask {

    // Render URL
    @Value("${app.service.url}")
    private String serviceUrl;

    @Scheduled(cron = "0 0/2 * * * ?")
    public void keepServiceAlive() {
        System.out.println("Keep-alive task executada a cada 14 minutos em: " + LocalDateTime.now());

        try {
            RestTemplate restTemplate = new RestTemplate();
            String response = restTemplate.getForObject(serviceUrl, String.class);
            System.out.println("Requisição para " + serviceUrl + " enviada com sucesso. Resposta: " + response);
        } catch (Exception e) {
            System.err.println("Erro ao enviar requisição para " + serviceUrl + ": " + e.getMessage());
        }
    }
}

package tech.pedronhamirre.fileapi.config;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.time.LocalDateTime;

@Component
public class KeepAliveTask {

    @Scheduled(cron = "0 0/14 * * * ?")
    public void keepServiceAlive() {
        System.out.println("Keep-alive task executada a cada 14 minutos em: " + LocalDateTime.now());
        String url = ServletUriComponentsBuilder.fromCurrentContextPath().toUriString();
        System.out.println("URL de keep-alive: " + url);
        try {
            RestTemplate restTemplate = new RestTemplate();
            String response = restTemplate.getForObject(url, String.class);

            System.out.println("Requisição para " + url + " enviada com sucesso. Resposta: " + response);
        } catch (Exception e) {
            System.err.println("Erro ao enviar requisição para " + url + ": " + e.getMessage());
        }
    }
}

package ru.artem.crptapi;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

@SpringBootApplication
public class CrptApiApplication {

    public static void main(String[] args) {
        ConfigurableApplicationContext ctx = SpringApplication.run(CrptApiApplication.class, args);
        CrptApi api = ctx.getBean(CrptApi.class);

        ExecutorService pool = Executors.newFixedThreadPool(10);

        // Создаём Description
        Document.Description description = new Document.Description();
        description.setParticipantInn("1234567890");

        // Создаём Product
        Document.Product product = new Document.Product();
        product.setCertificateDocument(Document.CertificateDocument.CONFORMITY_CERTIFICATE);
        product.setCertificateDocumentDate(LocalDate.of(2020, 1, 23));
        product.setCertificateDocumentNumber("CERT-123");
        product.setOwnerInn("1111111111");
        product.setProducerInn("2222222222");
        product.setProductionDate(LocalDate.of(2020, 1, 23));
        product.setTnvedCode("123456");
        product.setUitCode("UIT-001");
        product.setUituCode("UITU-001");

        // Создаём Document
        Document document = new Document(
                description,                  // req / description
                "DOC-001",                     // docId
                "NEW",                          // docStatus
                "TYPE-A",                       // docType
                true,                           // importRequest
                "1111111111",                   // ownerInn
                "3333333333",                   // participantInn
                "2222222222",                   // producerInn
                LocalDate.of(2020, 1, 23),      // productionDate
                Document.ProductionType.OWN_PRODUCTION, // productionType
                List.of(product),               // products
                LocalDate.of(2020, 1, 23),      // regDate
                "REG-001"                       // regNumber
        );

        for (int i = 0; i < 20; i++) {
            pool.submit(() -> {
                try {
                    api.callApi(document,"signature");
                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }
            });
        }

        pool.shutdown();
        api.shutdown();

    }

    @Bean
    public CrptApi crptApi() {
        return new CrptApi(TimeUnit.SECONDS, 5);
    }
    @Bean
    public ObjectMapper objectMapper() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.configure(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES, true);
        objectMapper.registerModule(new JavaTimeModule());
        return objectMapper;
    }

}

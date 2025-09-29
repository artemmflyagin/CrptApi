package ru.artem.crptapi;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.source.tree.YieldTree;
import lombok.*;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

public class CrptApi {

    private static final String PARSING_EXCEPTION_MSG = "Ошибка парсинга: ";
    private static final String CREATE_MSG = "Создано";
    private static final String DONT_CREATE_MSG = "Не создано";

    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
    private final Semaphore semaphore;

    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private DocumentMapper documentMapper;
    @Autowired
    private ApiClient apiClient;

    public CrptApi(TimeUnit timeUnit, int requestLimit) {
        this.semaphore = new Semaphore(requestLimit);

        Executors.newScheduledThreadPool(1)
                .scheduleAtFixedRate(
                        () -> {
                            semaphore.drainPermits();
                            semaphore.release(requestLimit);
                        },
                        0,
                        1,
                        timeUnit
                );
    }


    public void callApi(Document document, String signature) throws InterruptedException {
        semaphore.acquire();
        RequestDocument requestDocument = documentMapper.toRequestDocument(document, signature);
        ResponseEntity<Void> response = apiClient.createDocument(mapToString(requestDocument));

        if (response.getStatusCode().isSameCodeAs(HttpStatusCode.valueOf(201))) {
            System.out.println(CREATE_MSG);
        } else {
            System.out.println(DONT_CREATE_MSG);
        }

    }

    private String mapToString(RequestDocument requestDocument) {
        try {
            return objectMapper.writeValueAsString(requestDocument);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException(PARSING_EXCEPTION_MSG + e.getMessage());
        }
    }


    public void shutdown() {
        scheduler.shutdown();
    }
}

@Mapper(componentModel = "spring")
interface DocumentMapper {
    @Mapping(source = "document", target = "productDocument")
    @Mapping(target = "documentFormat", constant = "MANUAL")
    @Mapping(target = "type", constant = "LP_INTRODUCE_GOODS")
    @Mapping(source = "signature", target = "signature")
    RequestDocument toRequestDocument(Document document, String signature);
}

@Service
class ApiClient {

    private String TOKEN = "Bearer ...";
    private String AUTHORIZATION_HEADER = "Authorization";

    public static RestClient client;
    public static String baseUrl = "https://ismp.crpt.ru/";

    public ApiClient() {
        client = RestClient.builder()
                .requestFactory(new HttpComponentsClientHttpRequestFactory())
                .baseUrl(baseUrl)
                .messageConverters(c -> {
                    new MappingJackson2HttpMessageConverter();
                })
                .build();
    }

    public ResponseEntity<Void> createDocument(String document) {
        return client.post().uri(uri -> uri
                        .path("api/v3/lk/documents/create")
                        .build()
                )
                .contentType(MediaType.APPLICATION_JSON)
                .header(AUTHORIZATION_HEADER, TOKEN)
                .body(document)
                .retrieve()
                .toBodilessEntity();
    }
}

@AllArgsConstructor
@NoArgsConstructor
@Setter
@Getter
class RequestDocument {
    @NonNull
    @JsonProperty(value = "product_document", required = true)
    private Document productDocument;

    @NonNull
    @JsonProperty(value = "document_format", required = true)
    private DocumentFormat documentFormat;

    @NonNull
    @JsonProperty(value = "type", required = true)
    private Type type;

    @NonNull
    @JsonProperty(value = "signature", required = true)
    private String signature;
}


@AllArgsConstructor
@Setter
@Getter
class Document {

    @JsonProperty(value = "req", required = false)
    private Description description;

    @NonNull
    @JsonProperty(value = "doc_id", required = true)
    private String docId;

    @NonNull
    @JsonProperty(value = "doc_status", required = true)
    private String docStatus;

    @NonNull
    @JsonProperty(value = "doc_type", required = true)
    private String docType;

    @JsonProperty("importRequest")
    private boolean importRequest;

    @NonNull
    @JsonProperty(value = "owner_inn", required = true)
    private String ownerInn;

    @NonNull
    @JsonProperty(value = "participant_inn", required = true)
    private String participantInn;

    @NonNull
    @JsonProperty(value = "producer_inn", required = true)
    private String producerInn;

    @JsonProperty("production_date")
    private LocalDate productionDate;

    @NonNull
    @JsonProperty(value = "production_type", required = true)
    private ProductionType productionType;

    private List<Product> products;

    @NonNull
    @JsonProperty(value = "reg_date", required = true)
    private LocalDate regDate;

    @JsonProperty("reg_number")
    private String regNumber;

    // getters & setters
    @AllArgsConstructor
    @NoArgsConstructor
    @Setter
    @Getter
    public static class Description {
        @JsonProperty("participantInn")
        private String participantInn;
    }

    @AllArgsConstructor
    @NoArgsConstructor
    @Setter
    @Getter
    public static class Product {
        @JsonProperty("certificate_document")
        private CertificateDocument certificateDocument;

        @JsonProperty("certificate_document_date")
        private LocalDate certificateDocumentDate;

        @JsonProperty("certificate_document_number")
        private String certificateDocumentNumber;

        @NonNull
        @JsonProperty(value = "owner_inn", required = true)
        private String ownerInn;

        @NonNull
        @JsonProperty(value = "producer_inn", required = true)
        private String producerInn;

        @NonNull
        @JsonProperty(value = "production_date", required = true)
        private LocalDate productionDate;

        @NonNull
        @JsonProperty(value = "tnved_code", required = true)
        private String tnvedCode;

        @JsonProperty("uit_code")
        private String uitCode;

        @JsonProperty("uitu_code")
        private String uituCode;

        // getters & setters
    }

    enum CertificateDocument {
        CONFORMITY_CERTIFICATE,
        CONFORMITY_DECLARATIO;
    }

    enum ProductionType {
        OWN_PRODUCTION,
        CONTRACT_PRODUCTION;
    }
}

enum DocumentFormat {
    MANUAL
}

enum Type {
    LP_INTRODUCE_GOODS
}


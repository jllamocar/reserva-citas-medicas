package com.mitocode.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiEmbeddingModel;
import org.springframework.ai.reader.ExtractedTextFormatter;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.pdf.config.PdfDocumentReaderConfig;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/v1/rag")
@RequiredArgsConstructor
public class RAGController {

    private final OpenAiEmbeddingModel openAiEmbeddingModel;
    private final VectorStore vectorStore;
    private final OpenAiChatModel openAiChatModel;

    @GetMapping("/embedding")
    public Map<String, EmbeddingResponse> generate(@RequestParam String message){
        EmbeddingResponse response = openAiEmbeddingModel.embedForResponse(List.of(message));

        return Map.of("embedding", response);
    }

    @GetMapping("/ingest")
    public ResponseEntity<Void> ingest() {
        PagePdfDocumentReader pdfReader = new PagePdfDocumentReader("classpath:/pdf/farmacologia.pdf",
                PdfDocumentReaderConfig.builder()
                        .withPageTopMargin(0)
                        .withPageExtractedTextFormatter(ExtractedTextFormatter.builder()
                                .withNumberOfTopTextLinesToDelete(0)
                                .build())
                        .withPagesPerDocument(10) // agrupa hasta 10 páginas por Document
                        .build());

        //Leer el pdf
        List<Document> documents = pdfReader.read();
        //Dividir el contenido en fragmentos de 800 tokens
        TokenTextSplitter splitter = TokenTextSplitter.builder()
                .withChunkSize(800)
                .build();

        List<Document> chunks = splitter.apply(documents);
        vectorStore.add(chunks);

        return ResponseEntity.ok().build();
    }

    @GetMapping
    public ResponseEntity<String> ragPDF(@RequestParam String message){
        List<Document> results = vectorStore.similaritySearch(SearchRequest.builder().query(message).topK(2).build());

        String information = results.stream().map(Document::getText).collect(Collectors.joining("\n"));

        PromptTemplate promptTemplate = new PromptTemplate("Responde esta pregunta {message} con la siguiente información: {information}");

        Prompt prompt = promptTemplate.create(Map.of("message", message, "information", information));

        ChatResponse chatResponse = openAiChatModel.call(prompt);

        String result = chatResponse.getResult().getOutput().getText();

        return ResponseEntity.ok(result);
    }
}

package com.mitocode.service.impl;

import com.mitocode.dto.MedibotMessageDTO;
import com.mitocode.exception.MedibotException;
import com.mitocode.service.IMedibotService;
import com.mitocode.util.PromptLoader;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import com.mitocode.tool.ConsultTool;
import com.mitocode.tool.ExamTool;
import com.mitocode.tool.MedicTool;
import com.mitocode.tool.SpecialtyTool;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

//Usa el mismo modelo de OpenAI (Spring AI) que ChatController: no necesita otra API key
//Antes llamaba a la Messages API de Claude con RestClient; se cambio porque el proyecto ya tiene configurado OpenAI
@Slf4j
@Service
@RequiredArgsConstructor
public class MedibotServiceImpl implements IMedibotService {

    //Solo los ultimos turnos: limita el costo y el tamano de la peticion
    private static final int MAX_HISTORY = 20;

    private final OpenAiChatModel openAiChatModel;
    private final PromptLoader promptLoader;
    //Las mismas herramientas que usa el chatClient de AgentConfig: buscar examenes, medicos y consultas, y crear consultas
    private final ExamTool examTool;
    private final MedicTool medicTool;
    private final ConsultTool consultTool;
    //Solo para MediBot: traduce idSpecialty a nameSpecialty al listar medicos
    private final SpecialtyTool specialtyTool;

    private String systemPrompt;
    private ChatClient chatClient;

    @PostConstruct
    void init() {
        this.systemPrompt = promptLoader.load("medibot.md");
        //Sin memoria en el servidor: el frontend reenvia el historial en cada peticion
        this.chatClient = ChatClient.builder(openAiChatModel)
                .defaultTools(examTool, medicTool, consultTool, specialtyTool)
                .build();
    }

    @Override
    public String ask(String message, List<MedibotMessageDTO> history) {
        String reply;
        try {
            reply = chatClient.prompt(new Prompt(buildMessages(message, history)))
                    .call()
                    .content();
        } catch (RuntimeException ex) {
            //Solo el mensaje en el log: el detalle del proveedor no se expone al cliente
            log.error("No se pudo obtener respuesta del modelo para MediBot: {}", ex.getMessage());
            throw new MedibotException("MEDIBOT COULD NOT ANSWER");
        }

        if (reply == null || reply.isBlank()) {
            throw new MedibotException("MEDIBOT COULD NOT ANSWER");
        }
        return reply.trim();
    }

    //Prompt de sistema + historial reciente + mensaje actual. La conversacion empieza con un turno del usuario
    private List<Message> buildMessages(String message, List<MedibotMessageDTO> history) {
        List<Message> messages = new ArrayList<>();
        messages.add(new SystemMessage(systemPrompt));

        boolean started = false;
        if (history != null) {
            List<MedibotMessageDTO> recent = history.subList(Math.max(0, history.size() - MAX_HISTORY), history.size());
            for (MedibotMessageDTO turn : recent) {
                boolean isUser = "user".equals(turn.getRole());
                if (!started && !isUser) {
                    continue;
                }
                started = true;
                messages.add(isUser ? new UserMessage(turn.getContent()) : new AssistantMessage(turn.getContent()));
            }
        }

        messages.add(new UserMessage(message.trim()));
        return messages;
    }

}

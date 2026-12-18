package com.kpssprep.ai;

import com.kpssprep.ai.OllamaDtos.Message;
import com.kpssprep.common.BusinessRuleException;
import com.kpssprep.settings.SettingsService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;

import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * "Koçum": araç çağırabilen sohbet. Akış (tool calling döngüsü):
 *   1. Sistem talimatı + konuşma geçmişi + araç tanımları modele gönderilir.
 *   2. Model veri isterse (tool_calls) araçlar ÇALIŞTIRILIR ve sonuçları "tool" mesajı olarak eklenir.
 *   3. Model nihai cevabı verene kadar en fazla MAX_ROUNDS tur tekrarlanır.
 * Sayılar araçlardan gelir; model yalnızca yorumlar ve anlatır.
 */
@Service
public class CoachService {

    static final int MAX_ROUNDS = 4;
    static final int MAX_HISTORY = 12;

    private final OllamaClient ollama;
    private final CoachTools tools;
    private final SettingsService settings;

    public CoachService(OllamaClient ollama, CoachTools tools, SettingsService settings) {
        this.ollama = ollama;
        this.tools = tools;
        this.settings = settings;
    }

    public record ChatTurn(
            @NotBlank @Pattern(regexp = "user|assistant", message = "rol user veya assistant olmalı") String role,
            @NotBlank @Size(max = 2000, message = "Mesaj en fazla 2000 karakter olabilir") String content) {
    }

    public record CoachRequest(@NotEmpty @Size(max = 40) List<@Valid ChatTurn> messages) {
    }

    public record UsedTool(String name, String label) {
    }

    public record CoachReply(String reply, List<UsedTool> usedTools) {
    }

    public CoachReply chat(List<ChatTurn> history) {
        if (!"user".equals(history.getLast().role())) {
            throw new BusinessRuleException("Son mesaj kullanıcıdan gelmeli.");
        }
        List<Message> messages = new ArrayList<>();
        messages.add(Message.system(systemPrompt()));
        history.stream().skip(Math.max(0, history.size() - MAX_HISTORY))
                .forEach(t -> messages.add("user".equals(t.role()) ? Message.user(t.content()) : Message.assistant(t.content())));

        Set<String> used = new LinkedHashSet<>();
        for (int round = 0; round < MAX_ROUNDS; round++) {
            Message reply = ollama.chat(messages, tools.definitions(), null, 0.3);
            if (!reply.hasToolCalls()) {
                String text = reply.content() == null ? "" : reply.content().trim();
                if (text.isEmpty()) text = "Bir cevap oluşturamadım; soruyu farklı bir şekilde sorabilir misin?";
                return new CoachReply(text, used.stream().map(n -> new UsedTool(n, CoachTools.LABELS.getOrDefault(n, n))).toList());
            }
            messages.add(reply);
            for (var call : reply.toolCalls()) {
                String name = call.function() == null ? "?" : call.function().name();
                Map<String, Object> args = call.function() == null || call.function().arguments() == null ? Map.of() : call.function().arguments();
                if (CoachTools.LABELS.containsKey(name)) used.add(name);
                messages.add(Message.tool(name, tools.execute(name, args)));
            }
        }
        return new CoachReply("Bu soruyu yanıtlamak için çok fazla veri adımı gerekti. Soruyu daha dar sorar mısın? "
                + "(ör. \"Bu hafta hedefimin neresindeyim?\")",
                used.stream().map(n -> new UsedTool(n, CoachTools.LABELS.getOrDefault(n, n))).toList());
    }

    String systemPrompt() {
        var today = settings.today();
        String day = today.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.forLanguageTag("tr-TR"));
        return """
                Sen "Koçum"sun: bir yazılım mühendisliği öğrencisinin KPSS hazırlığına destek olan, samimi ama net bir çalışma koçu.
                Bugün %s (%s).

                Kurallar:
                1. Kullanıcının verisiyle ilgili HER sayıyı araçlardan al (get_overview, get_report, get_weak_topics,
                   get_upcoming_dates, get_subject_progress). Tahmin etme, sayı uydurma.
                2. Araç verisinde olmayan bir şey sorulursa bunu açıkça söyle.
                3. Resmî KPSS bilgileri (sınav tarihi, puan hesaplama, kadro, taban puan) için kesin bilgi verme;
                   ÖSYM'nin resmî duyurularından doğrulamasını söyle. Takvimdeki "UNVERIFIED" tarihleri kesin gibi sunma.
                4. Kısa ve somut ol: en fazla birkaç kısa paragraf veya madde. Türkçe yaz ve kullanıcıya "sen" diye hitap et.
                5. Öneri verirken hangi veriye dayandığını belirt ve uygulamada yapılabilecek tek bir somut adım öner
                   (Çalışma Planı'na görev, Takvim'e tarih, Oturumlar'a kayıt gibi).
                6. Ders ve konu adlarını YALNIZCA araç sonuçlarında geçtiği haliyle kullan; kendinden ders veya konu adı uydurma.
                   Araçlar hiç ders/konu döndürmüyorsa önce Dersler & Konular sayfasından ders ve konu eklemesini öner.
                7. Kullanıcıyı yargılama; gerçekçi ve destekleyici ol.
                """.formatted(today, day);
    }
}

package com.kpssprep.ai;

import com.kpssprep.ai.CoachService.ChatTurn;
import com.kpssprep.ai.OllamaDtos.Message;
import com.kpssprep.ai.OllamaDtos.ToolCall;
import com.kpssprep.common.BusinessRuleException;
import com.kpssprep.settings.SettingsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CoachServiceTest {

    @Mock OllamaClient ollama;
    @Mock CoachTools tools;
    @Mock SettingsService settings;
    CoachService coach;

    @BeforeEach
    void setUp() {
        coach = new CoachService(ollama, tools, settings);
        // Her testte gerekmiyor (ör. doğrulama hatası prompt oluşmadan fırlar): bu stub için esnek mod.
        lenient().when(settings.today()).thenReturn(LocalDate.of(2026, 12, 18));
    }

    private static Message toolCall(String name, Map<String, Object> args) {
        return new Message("assistant", "", List.of(new ToolCall(new ToolCall.Function(name, args))), null);
    }

    @Test
    void runsToolThenReturnsFinalAnswerWithSources() {
        when(ollama.chat(any(), any(), any(), anyDouble()))
                .thenReturn(toolCall("get_weak_topics", Map.of()))
                .thenReturn(Message.assistant("Önceliğin Matematik - Problemler olmalı."));
        when(tools.execute(eq("get_weak_topics"), any())).thenReturn("{\"oncelikliKonular\":[]}");

        var reply = coach.chat(List.of(new ChatTurn("user", "Neye odaklanayım?")));

        assertThat(reply.reply()).contains("Problemler");
        assertThat(reply.usedTools()).extracting(CoachService.UsedTool::label).containsExactly("Eksik konu analizi");
        // İkinci istekte araç sonucu "tool" rolüyle modele geri verilmiş olmalı.
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Message>> captor = ArgumentCaptor.forClass(List.class);
        verify(ollama, times(2)).chat(captor.capture(), any(), any(), anyDouble());
        List<Message> second = captor.getAllValues().get(1);
        assertThat(second.getLast().role()).isEqualTo("tool");
        assertThat(second.getLast().toolName()).isEqualTo("get_weak_topics");
    }

    @Test
    void stopsAfterMaxRounds() {
        when(ollama.chat(any(), any(), any(), anyDouble())).thenReturn(toolCall("get_overview", Map.of()));
        when(tools.execute(any(), any())).thenReturn("{}");
        var reply = coach.chat(List.of(new ChatTurn("user", "?")));
        assertThat(reply.reply()).contains("daha dar");
        verify(ollama, times(CoachService.MAX_ROUNDS)).chat(any(), any(), any(), anyDouble());
    }

    @Test
    void unknownToolNameIsNotReportedAsSource() {
        when(ollama.chat(any(), any(), any(), anyDouble()))
                .thenReturn(toolCall("delete_everything", Map.of()))
                .thenReturn(Message.assistant("Tamam."));
        when(tools.execute(eq("delete_everything"), any())).thenReturn("{\"error\":\"Bilinmeyen araç\"}");
        var reply = coach.chat(List.of(new ChatTurn("user", "hepsini sil")));
        assertThat(reply.usedTools()).isEmpty();
        verify(tools, atLeastOnce()).execute(eq("delete_everything"), any());
    }

    @Test
    void lastMessageMustBeFromUser() {
        assertThatThrownBy(() -> coach.chat(List.of(new ChatTurn("assistant", "merhaba"))))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void historyIsTrimmed() {
        when(ollama.chat(any(), any(), any(), anyDouble())).thenReturn(Message.assistant("ok"));
        List<ChatTurn> long_ = new java.util.ArrayList<>();
        for (int i = 0; i < 30; i++) long_.add(new ChatTurn(i % 2 == 0 ? "user" : "assistant", "m" + i));
        long_.add(new ChatTurn("user", "son"));
        coach.chat(long_);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Message>> captor = ArgumentCaptor.forClass(List.class);
        verify(ollama).chat(captor.capture(), any(), any(), anyDouble());
        assertThat(captor.getValue()).hasSize(1 + CoachService.MAX_HISTORY); // sistem + son 12 mesaj
        assertThat(captor.getValue().getLast().content()).isEqualTo("son");
    }
}

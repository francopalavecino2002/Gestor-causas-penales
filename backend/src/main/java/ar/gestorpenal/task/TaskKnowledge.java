package ar.gestorpenal.task;

import ar.gestorpenal.knowledge.KnowledgeItem;
import ar.gestorpenal.knowledge.KnowledgeItem.Kind;
import ar.gestorpenal.knowledge.KnowledgeText;
import ar.gestorpenal.security.AuthenticatedUser;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Tasks written as text for the AI assistant's chat (ADR-0051), through the Tareas screen's search. */
@Service
public class TaskKnowledge {

    private final TaskService service;

    TaskKnowledge(TaskService service) {
        this.service = service;
    }

    /** Pending tasks of the firm the user can see, at most {@code limit}. */
    public List<KnowledgeItem> pending(AuthenticatedUser user, int limit) {
        return search(user, null, limit);
    }

    /** Tasks of the case, pending and done, at most {@code limit}. */
    public List<KnowledgeItem> ofCase(AuthenticatedUser user, UUID caseId, int limit) {
        try {
            return search(user, caseId, limit);
        } catch (TaskNotFoundException notVisible) {
            return List.of();
        }
    }

    private List<KnowledgeItem> search(AuthenticatedUser user, UUID caseId, int limit) {
        TaskStatus status = caseId == null ? TaskStatus.PENDING : null;
        TaskFilter filter = new TaskFilter(null, null, caseId, null, status, false, null, false);
        return service.search(user, filter, 0, limit).items().stream().map(TaskKnowledge::item).toList();
    }

    private static KnowledgeItem item(TaskView task) {
        KnowledgeText text = KnowledgeText.lines()
                .add("Tarea", task.title())
                .add("Causa", task.caseRef() == null ? null : task.caseRef().caption())
                .add("Audiencia", task.hearing() == null
                        ? null
                        : task.hearing().typeName() + " del " + KnowledgeText.dayAndTime(task.hearing().startsAt()))
                .add("Responsable", task.responsible() == null ? null : task.responsible().displayName())
                .add("Para el", KnowledgeText.day(task.dueDate()))
                .add("Estado", task.status() == TaskStatus.DONE ? "hecha" : task.overdue() ? "pendiente y atrasada" : "pendiente")
                .add("Notas", task.notes());
        UUID caseId = task.caseRef() == null ? null : task.caseRef().id();
        String caption = task.caseRef() == null ? null : task.caseRef().caption();
        return new KnowledgeItem(Kind.TASK, task.id(), caseId, caption, task.title(), text.build());
    }
}

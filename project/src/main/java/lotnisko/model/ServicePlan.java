package lotnisko.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Plan obsługi samolotu: zadania ułożone w kolejności wynikającej z zależności. */
public class ServicePlan {
    private final Aircraft aircraft;
    private final List<ServiceTask> tasks = new ArrayList<>();

    public ServicePlan(Aircraft aircraft, Collection<TaskType> types) {
        this.aircraft = aircraft;
        for (TaskType type : types) {
            tasks.add(new ServiceTask(type, aircraft));
        }
        if (find(TaskType.PUSHBACK) == null) {
            tasks.add(new ServiceTask(TaskType.PUSHBACK, aircraft));
        }
        sort();
    }

    /** Kolejność stałych w TaskType jest zgodna z zależnościami. */
    private void sort() {
        tasks.sort(Comparator.comparing(ServiceTask::getType));
    }

    public ServiceTask find(TaskType type) {
        for (ServiceTask task : tasks) {
            if (task.getType() == type) {
                return task;
            }
        }
        return null;
    }

    /** Najkrótszy możliwy czas do końca obsługi (ścieżka krytyczna), bez dojazdów. */
    public double getRemainingTime() {
        double longest = 0;
        for (ServiceTask task : tasks) {
            longest = Math.max(longest, finishTime(task));
        }
        return longest;
    }

    private double finishTime(ServiceTask task) {
        double start = 0;
        for (ServiceTask other : tasks) {
            if (task.getType().getRequires().contains(other.getType())) {
                start = Math.max(start, finishTime(other));
            }
        }
        return start + (task.isDone() ? 0 : task.getRemaining());
    }

    public double getProgress() {
        double done = 0;
        double total = 0;
        for (ServiceTask task : tasks) {
            total += task.getType().getDuration();
            done += task.getProgress() * task.getType().getDuration();
        }
        return done / total;
    }

    public List<ServiceTask> getTasks() {
        return Collections.unmodifiableList(tasks);
    }
}

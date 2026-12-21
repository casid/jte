package gg.jte.gradle;

import org.gradle.api.Project;
import org.gradle.api.provider.Provider;

import java.util.Objects;

final class ProjectNamespace {

    private ProjectNamespace() {
    }

    static Provider<String> convention(Project project) {
        return project.provider(() -> {
            String group = Objects.toString(project.getGroup(), "");
            return group.isEmpty() ? project.getName() : group + "/" + project.getName();
        });
    }
}

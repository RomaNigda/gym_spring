package io.github.romanigda.gym_spring;

import io.github.romanigda.gym_spring.domain.Trainee;
import io.github.romanigda.gym_spring.domain.Trainer;
import io.github.romanigda.gym_spring.domain.TrainingType;
import io.github.romanigda.gym_spring.dto.NewTraining;
import io.github.romanigda.gym_spring.dto.TraineeTrainingCriteria;
import io.github.romanigda.gym_spring.facade.GymFacade;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;

import java.time.LocalDate;
import java.util.List;

@SpringBootApplication(exclude = {FlywayAutoConfiguration.class, HibernateJpaAutoConfiguration.class})
public class GymSpringApplication {

    public static void main(String[] args) {
        if (args.length == 1 && "--demo".equals(args[0])) {
            runDemo();
            return;
        }
        SpringApplication.run(GymSpringApplication.class, args);
    }

    private static void runDemo() {
        try (var context = new SpringApplicationBuilder(GymSpringApplication.class)
                .web(WebApplicationType.NONE)
                .run()) {
            var facade = context.getBean(GymFacade.class);

            var trainerRegistration = facade.createTrainer(
                    new Trainer("John", "Doe", true, new TrainingType(null, "CARDIO")));
            var traineeRegistration = facade.createTrainee(
                    new Trainee("Jane", "Smith", true, LocalDate.of(1995, 5, 20), "Kyiv"));

            Trainee trainee = traineeRegistration.profile();
            Trainer trainer = trainerRegistration.profile();
            String traineeUsername = trainee.getUsername();
            String traineePassword = traineeRegistration.generatedPassword();
            String trainerUsername = trainer.getUsername();
            String trainerPassword = trainerRegistration.generatedPassword();

            System.out.println("Created: " + trainer + "\nCreated: " + trainee);

            System.out.println("Not assigned trainers: "
                    + facade.selectTrainersNotAssignedToTrainee(traineeUsername, traineePassword).size());

            facade.addTraining(trainerUsername, trainerPassword,
                    new NewTraining(traineeUsername, trainerUsername,
                            "Morning run", null, LocalDate.now(), 45));

            facade.selectTraineeTrainings(traineeUsername, traineePassword, TraineeTrainingCriteria.empty())
                    .forEach(System.out::println);

            facade.updateTraineeTrainers(traineeUsername, traineePassword, List.of(trainerUsername));
            System.out.println("Trainee active after toggle: "
                    + facade.toggleTraineeActive(traineeUsername, traineePassword));

            facade.deleteTrainee(traineeUsername, traineePassword);
            System.out.println("Deleted trainee " + traineeUsername);
        }
    }
}

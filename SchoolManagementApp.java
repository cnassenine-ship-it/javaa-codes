import javafx.application.Application;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.StringExpression;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.StringProperty;
import javafx.beans.value.ObservableValue;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.time.LocalDate;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Part 2 - School Management System (JavaFX).
 *
 * Modules: 1) Login  2) Student registration  3) Teacher management
 *          4) Grade management  5) CRUD operations  6) TableView
 *
 * Structure (all in one file so it is easy to run; each section can be moved
 * to its own package: model / data / ui):
 *   MODEL   : Person (abstract) -> Student, Teacher ; Grade
 *   DATA    : DataStore (in-memory ObservableLists + sample data)
 *   UI      : LoginView, MainView, CrudView<T> (abstract) -> StudentView, TeacherView, GradeView
 */
public class SchoolManagementApp extends Application {

    private Stage stage;

    @Override
    public void start(Stage primaryStage) {
        stage = primaryStage;
        stage.setTitle("School Management System");
        showLogin();
        stage.show();
    }

    private void showLogin() {
        stage.setScene(new Scene(new LoginView(this::showMain).getRoot(), 460, 440));
        stage.centerOnScreen();
    }

    private void showMain(String username) {
        stage.setScene(new Scene(new MainView(username, this::showLogin).getRoot(), 1050, 660));
        stage.centerOnScreen();
    }

    public static void main(String[] args) {
        launch(args);
    }

    // =====================================================================
    //  MODEL
    // =====================================================================

    /** Base class: what students and teachers have in common (inheritance). */
    public static abstract class Person {
        private final int id;
        private final StringProperty firstName = new SimpleStringProperty();
        private final StringProperty lastName = new SimpleStringProperty();
        private final StringProperty email = new SimpleStringProperty();
        private final StringExpression fullName = Bindings.concat(firstName, " ", lastName);

        protected Person(int id, String firstName, String lastName, String email) {
            this.id = id;
            this.firstName.set(firstName);
            this.lastName.set(lastName);
            this.email.set(email);
        }

        public int getId()                          { return id; }
        public String getFirstName()                { return firstName.get(); }
        public String getLastName()                 { return lastName.get(); }
        public String getEmail()                    { return email.get(); }
        public String getFullName()                 { return getFirstName() + " " + getLastName(); }
        public StringProperty firstNameProperty()   { return firstName; }
        public StringProperty lastNameProperty()    { return lastName; }
        public StringProperty emailProperty()       { return email; }
        public StringExpression fullNameProperty()  { return fullName; }

        @Override public String toString()          { return getFullName(); }
    }

    public static class Student extends Person {
        private final ObjectProperty<LocalDate> birthDate = new SimpleObjectProperty<>();
        private final StringProperty gender = new SimpleStringProperty();
        private final StringProperty className = new SimpleStringProperty();

        public Student(int id, String first, String last, String email,
                       LocalDate birthDate, String gender, String className) {
            super(id, first, last, email);
            this.birthDate.set(birthDate);
            this.gender.set(gender);
            this.className.set(className);
        }

        public LocalDate getBirthDate()                   { return birthDate.get(); }
        public String getGender()                         { return gender.get(); }
        public String getClassName()                      { return className.get(); }
        public ObjectProperty<LocalDate> birthDateProperty() { return birthDate; }
        public StringProperty genderProperty()            { return gender; }
        public StringProperty classNameProperty()         { return className; }
    }

    public static class Teacher extends Person {
        private final StringProperty subject = new SimpleStringProperty();
        private final StringProperty phone = new SimpleStringProperty();

        public Teacher(int id, String first, String last, String email, String subject, String phone) {
            super(id, first, last, email);
            this.subject.set(subject);
            this.phone.set(phone);
        }

        public String getSubject()                  { return subject.get(); }
        public String getPhone()                    { return phone.get(); }
        public StringProperty subjectProperty()     { return subject; }
        public StringProperty phoneProperty()       { return phone; }
    }

    /** A score (out of 20) of one student in one subject. */
    public static class Grade {
        private final int id;
        private final Student student;
        private final StringProperty subject = new SimpleStringProperty();
        private final DoubleProperty score = new SimpleDoubleProperty();

        public Grade(int id, Student student, String subject, double score) {
            this.id = id;
            this.student = student;
            this.subject.set(subject);
            this.score.set(score);
        }

        public int getId()                          { return id; }
        public Student getStudent()                 { return student; }
        public String getSubject()                  { return subject.get(); }
        public double getScore()                    { return score.get(); }
        public StringProperty subjectProperty()     { return subject; }
        public DoubleProperty scoreProperty()       { return score; }

        public String getAppreciation() {
            double s = getScore();
            if (s >= 16) return "Excellent";
            if (s >= 14) return "Very good";
            if (s >= 12) return "Good";
            if (s >= 10) return "Pass";
            return "Fail";
        }
    }

    // =====================================================================
    //  DATA (in-memory; the ObservableLists keep every TableView in sync)
    // =====================================================================

    static final class DataStore {
        static final ObservableList<Student> students = FXCollections.observableArrayList();
        static final ObservableList<Teacher> teachers = FXCollections.observableArrayList();
        static final ObservableList<Grade> grades = FXCollections.observableArrayList();
        private static int studentSeq = 1, teacherSeq = 1, gradeSeq = 1;

        static int nextStudentId() { return studentSeq++; }
        static int nextTeacherId() { return teacherSeq++; }
        static int nextGradeId()   { return gradeSeq++; }

        /** Demo credentials. A real app would check a hashed password in a database. */
        static boolean authenticate(String user, String password) {
            return "admin".equals(user) && "admin123".equals(password);
        }

        /** A student's grades must disappear with the student. */
        static void deleteStudent(Student s) {
            grades.removeIf(g -> g.getStudent() == s);
            students.remove(s);
        }

        static {
            Student a = new Student(nextStudentId(), "Amine", "Bensalem", "amine@school.dz", LocalDate.of(2008, 3, 12), "Male", "2AS-1");
            Student b = new Student(nextStudentId(), "Yasmine", "Khelifi", "yasmine@school.dz", LocalDate.of(2007, 9, 4), "Female", "3AS-2");
            Student c = new Student(nextStudentId(), "Rayan", "Merabet", "", LocalDate.of(2008, 11, 23), "Male", "2AS-1");
            students.addAll(a, b, c);
            teachers.add(new Teacher(nextTeacherId(), "Karim", "Mansouri", "karim@school.dz", "Mathematics", "0550123456"));
            teachers.add(new Teacher(nextTeacherId(), "Nadia", "Ouali", "nadia@school.dz", "Physics", "0661234567"));
            grades.add(new Grade(nextGradeId(), a, "Mathematics", 15.5));
            grades.add(new Grade(nextGradeId(), a, "Physics", 12));
            grades.add(new Grade(nextGradeId(), b, "Mathematics", 17.25));
            grades.add(new Grade(nextGradeId(), c, "Physics", 8.5));
        }
    }

    // =====================================================================
    //  UI HELPERS
    // =====================================================================

    static final class Ui {
        private Ui() { }

        /** Adds a column to a TableView; the getter returns the observable value to display. */
        static <S, T> void addColumn(TableView<S> table, String title, double width,
                                     Function<S, ObservableValue<T>> getter) {
            TableColumn<S, T> col = new TableColumn<>(title);
            col.setPrefWidth(width);
            col.setCellValueFactory(cd -> getter.apply(cd.getValue()));
            table.getColumns().add(col);
        }

        static GridPane form(String[] labels, Node... fields) {
            GridPane grid = new GridPane();
            grid.setHgap(10);
            grid.setVgap(10);
            for (int i = 0; i < labels.length; i++) {
                grid.add(new Label(labels[i]), 0, i);
                grid.add(fields[i], 1, i);
                GridPane.setHgrow(fields[i], Priority.ALWAYS);
                ((Region) fields[i]).setMaxWidth(Double.MAX_VALUE);
            }
            return grid;
        }

        static Button button(String text, String color) {
            Button b = new Button(text);
            b.setStyle("-fx-background-color:" + color + ";-fx-text-fill:white;-fx-font-weight:bold;-fx-cursor:hand;");
            return b;
        }

        static void say(Label label, String text, boolean ok) {
            label.setText(text);
            label.setStyle("-fx-text-fill:" + (ok ? "#2e7d32" : "#c62828") + ";-fx-font-weight:bold;");
        }

        static boolean confirm(String message) {
            Alert alert = new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.YES, ButtonType.NO);
            alert.setTitle("Confirmation");
            alert.setHeaderText(null);
            return alert.showAndWait().filter(b -> b == ButtonType.YES).isPresent();
        }

        static boolean isEmail(String s) {
            return s.matches("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$");
        }
    }

    // =====================================================================
    //  LOGIN
    // =====================================================================

    static final class LoginView {
        private final StackPane root = new StackPane();

        LoginView(Consumer<String> onSuccess) {
            Label title = new Label("School Management");
            title.setStyle("-fx-font-size:24px;-fx-font-weight:bold;-fx-text-fill:#1b2a49;");
            Label subtitle = new Label("Sign in to continue");
            subtitle.setStyle("-fx-text-fill:#667085;");

            TextField user = new TextField();
            user.setPromptText("Username");
            PasswordField pass = new PasswordField();
            pass.setPromptText("Password");
            Label error = new Label();
            error.setStyle("-fx-text-fill:#c62828;");
            Label hint = new Label("Demo account:  admin / admin123");
            hint.setStyle("-fx-text-fill:#98a2b3;-fx-font-size:11px;");

            Button login = Ui.button("Login", "#1565c0");
            login.setMaxWidth(Double.MAX_VALUE);
            login.setDefaultButton(true);                   // ENTER triggers login
            login.setOnAction(e -> {
                String u = user.getText().trim();
                if (DataStore.authenticate(u, pass.getText())) {
                    onSuccess.accept(u);
                } else {
                    error.setText("Invalid username or password.");
                    pass.clear();
                }
            });

            VBox card = new VBox(12, title, subtitle, user, pass, login, error, hint);
            card.setAlignment(Pos.CENTER);
            card.setPadding(new Insets(30));
            card.setMaxSize(320, Region.USE_PREF_SIZE);
            card.setStyle("-fx-background-color:white;-fx-background-radius:12;"
                    + "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.35),20,0,0,4);");

            root.getChildren().add(card);
            root.setStyle("-fx-background-color:linear-gradient(to bottom right,#1e3c72,#2a5298);");
        }

        Parent getRoot() { return root; }
    }

    // =====================================================================
    //  MAIN WINDOW (tabs)
    // =====================================================================

    static final class MainView {
        private final BorderPane root = new BorderPane();

        MainView(String username, Runnable onLogout) {
            Label title = new Label("School Management System");
            title.setStyle("-fx-font-size:18px;-fx-font-weight:bold;-fx-text-fill:white;");
            Label who = new Label("Signed in as " + username);
            who.setStyle("-fx-text-fill:#dce6ff;");
            Button logout = Ui.button("Logout", "#c62828");
            logout.setOnAction(e -> { if (Ui.confirm("Log out?")) onLogout.run(); });
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);

            HBox header = new HBox(12, title, spacer, who, logout);
            header.setAlignment(Pos.CENTER_LEFT);
            header.setPadding(new Insets(12, 16, 12, 16));
            header.setStyle("-fx-background-color:#1b2a49;");

            TabPane tabs = new TabPane(
                    new Tab("Students", new StudentView().getRoot()),
                    new Tab("Teachers", new TeacherView().getRoot()),
                    new Tab("Grades", new GradeView().getRoot()));
            tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

            Label status = new Label();
            status.textProperty().bind(Bindings.concat(
                    "Students: ", Bindings.size(DataStore.students),
                    "     Teachers: ", Bindings.size(DataStore.teachers),
                    "     Grades: ", Bindings.size(DataStore.grades)));
            status.setPadding(new Insets(6, 16, 6, 16));

            root.setTop(header);
            root.setCenter(tabs);
            root.setBottom(status);
        }

        Parent getRoot() { return root; }
    }

    // =====================================================================
    //  GENERIC CRUD SCREEN (template method pattern)
    //  The base class builds the TableView, search box, form buttons and the
    //  Add / Update / Delete / Clear logic. Subclasses only describe their form.
    // =====================================================================

    static abstract class CrudView<T> {
        protected final BorderPane root = new BorderPane();
        protected final TableView<T> table = new TableView<>();
        protected final Label message = new Label();
        private final TextField search = new TextField();
        private final ObservableList<T> source;
        private final FilteredList<T> filtered;

        protected CrudView(ObservableList<T> source) {
            this.source = source;
            this.filtered = new FilteredList<>(source, x -> true);
        }

        // ---- hooks implemented by each module ----
        protected abstract String searchText(T item);
        protected abstract void showInForm(T itemOrNull);   // null = clear the form
        protected abstract boolean validateForm();          // must call fail(...) when invalid
        protected abstract T createFromForm();
        protected abstract void applyFormTo(T item);
        protected void remove(T item) { source.remove(item); }
        protected void afterChange() { }

        protected final boolean fail(String text) {
            Ui.say(message, text, false);
            return false;
        }

        /** Called by the subclass constructor once its columns and form fields exist. */
        protected final void build(String formTitle, GridPane form) {
            // search -> FilteredList -> SortedList -> TableView (click a header to sort)
            search.setPromptText("Search...");
            search.textProperty().addListener((o, old, q) -> {
                String needle = q == null ? "" : q.trim().toLowerCase();
                filtered.setPredicate(x -> needle.isEmpty() || searchText(x).toLowerCase().contains(needle));
                afterChange();
            });
            SortedList<T> sorted = new SortedList<>(filtered);
            sorted.comparatorProperty().bind(table.comparatorProperty());
            table.setItems(sorted);
            table.setPlaceholder(new Label("No records"));

            // selecting a row fills the form (for Update / Delete)
            table.getSelectionModel().selectedItemProperty().addListener((o, old, item) -> {
                showInForm(item);
                message.setText("");
            });

            Button add = Ui.button("Add", "#2e7d32");
            Button update = Ui.button("Update", "#1565c0");
            Button delete = Ui.button("Delete", "#c62828");
            Button clear = Ui.button("Clear", "#616161");

            add.setOnAction(e -> {                                   // CREATE
                if (!validateForm()) return;
                source.add(createFromForm());
                table.getSelectionModel().clearSelection();
                showInForm(null);
                afterChange();
                Ui.say(message, "Record added.", true);
            });
            update.setOnAction(e -> {                                // UPDATE
                T selected = table.getSelectionModel().getSelectedItem();
                if (selected == null) { fail("Select a row in the table first."); return; }
                if (!validateForm()) return;
                applyFormTo(selected);
                table.refresh();
                afterChange();
                Ui.say(message, "Record updated.", true);
            });
            delete.setOnAction(e -> {                                // DELETE
                T selected = table.getSelectionModel().getSelectedItem();
                if (selected == null) { fail("Select a row in the table first."); return; }
                if (!Ui.confirm("Delete the selected record?")) return;
                remove(selected);
                table.getSelectionModel().clearSelection();
                afterChange();
                Ui.say(message, "Record deleted.", true);
            });
            clear.setOnAction(e -> {
                table.getSelectionModel().clearSelection();
                showInForm(null);
                message.setText("");
            });

            Label heading = new Label(formTitle);
            heading.setStyle("-fx-font-size:16px;-fx-font-weight:bold;");
            message.setWrapText(true);
            VBox side = new VBox(14, heading, form, new HBox(6, add, update, delete, clear), message);
            side.setPadding(new Insets(16));
            side.setPrefWidth(330);
            side.setStyle("-fx-background-color:#f4f6f8;");

            HBox searchBar = new HBox(8, new Label("Search:"), search);
            searchBar.setAlignment(Pos.CENTER_LEFT);
            searchBar.setPadding(new Insets(10));
            HBox.setHgrow(search, Priority.ALWAYS);

            root.setTop(searchBar);
            root.setCenter(table);
            root.setRight(side);
        }

        Node getRoot() { return root; }
    }

    // =====================================================================
    //  STUDENTS
    // =====================================================================

    static final class StudentView extends CrudView<Student> {
        private final TextField firstName = new TextField();
        private final TextField lastName = new TextField();
        private final DatePicker birth = new DatePicker();
        private final ComboBox<String> gender = new ComboBox<>(FXCollections.observableArrayList("Male", "Female"));
        private final TextField className = new TextField();
        private final TextField email = new TextField();

        StudentView() {
            super(DataStore.students);
            Ui.addColumn(table, "ID", 50, s -> new ReadOnlyObjectWrapper<Integer>(s.getId()));
            Ui.addColumn(table, "First name", 110, s -> s.firstNameProperty());
            Ui.addColumn(table, "Last name", 110, s -> s.lastNameProperty());
            Ui.addColumn(table, "Birth date", 100, s -> s.birthDateProperty());
            Ui.addColumn(table, "Gender", 70, s -> s.genderProperty());
            Ui.addColumn(table, "Class", 80, s -> s.classNameProperty());
            Ui.addColumn(table, "Email", 170, s -> s.emailProperty());

            className.setPromptText("e.g. 2AS-1");
            build("Student registration", Ui.form(
                    new String[]{"First name", "Last name", "Birth date", "Gender", "Class", "Email"},
                    firstName, lastName, birth, gender, className, email));
        }

        @Override protected String searchText(Student s) {
            return s.getFullName() + " " + s.getClassName() + " " + s.getEmail();
        }

        @Override protected void showInForm(Student s) {
            firstName.setText(s == null ? "" : s.getFirstName());
            lastName.setText(s == null ? "" : s.getLastName());
            birth.setValue(s == null ? null : s.getBirthDate());
            gender.setValue(s == null ? null : s.getGender());
            className.setText(s == null ? "" : s.getClassName());
            email.setText(s == null ? "" : s.getEmail());
        }

        @Override protected boolean validateForm() {
            if (firstName.getText().isBlank() || lastName.getText().isBlank() || birth.getValue() == null
                    || gender.getValue() == null || className.getText().isBlank())
                return fail("First name, last name, birth date, gender and class are required.");
            if (birth.getValue().isAfter(LocalDate.now()))
                return fail("Birth date cannot be in the future.");
            if (!email.getText().isBlank() && !Ui.isEmail(email.getText().trim()))
                return fail("Invalid email address.");
            return true;
        }

        @Override protected Student createFromForm() {
            return new Student(DataStore.nextStudentId(), firstName.getText().trim(), lastName.getText().trim(),
                    email.getText().trim(), birth.getValue(), gender.getValue(), className.getText().trim());
        }

        @Override protected void applyFormTo(Student s) {
            s.firstNameProperty().set(firstName.getText().trim());
            s.lastNameProperty().set(lastName.getText().trim());
            s.birthDateProperty().set(birth.getValue());
            s.genderProperty().set(gender.getValue());
            s.classNameProperty().set(className.getText().trim());
            s.emailProperty().set(email.getText().trim());
        }

        @Override protected void remove(Student s) {
            DataStore.deleteStudent(s);                       // also removes the student's grades
        }
    }

    // =====================================================================
    //  TEACHERS
    // =====================================================================

    static final class TeacherView extends CrudView<Teacher> {
        private final TextField firstName = new TextField();
        private final TextField lastName = new TextField();
        private final TextField subject = new TextField();
        private final TextField email = new TextField();
        private final TextField phone = new TextField();

        TeacherView() {
            super(DataStore.teachers);
            Ui.addColumn(table, "ID", 50, t -> new ReadOnlyObjectWrapper<Integer>(t.getId()));
            Ui.addColumn(table, "First name", 110, t -> t.firstNameProperty());
            Ui.addColumn(table, "Last name", 110, t -> t.lastNameProperty());
            Ui.addColumn(table, "Subject", 110, t -> t.subjectProperty());
            Ui.addColumn(table, "Email", 170, t -> t.emailProperty());
            Ui.addColumn(table, "Phone", 100, t -> t.phoneProperty());

            build("Teacher management", Ui.form(
                    new String[]{"First name", "Last name", "Subject", "Email", "Phone"},
                    firstName, lastName, subject, email, phone));
        }

        @Override protected String searchText(Teacher t) {
            return t.getFullName() + " " + t.getSubject() + " " + t.getEmail();
        }

        @Override protected void showInForm(Teacher t) {
            firstName.setText(t == null ? "" : t.getFirstName());
            lastName.setText(t == null ? "" : t.getLastName());
            subject.setText(t == null ? "" : t.getSubject());
            email.setText(t == null ? "" : t.getEmail());
            phone.setText(t == null ? "" : t.getPhone());
        }

        @Override protected boolean validateForm() {
            if (firstName.getText().isBlank() || lastName.getText().isBlank() || subject.getText().isBlank())
                return fail("First name, last name and subject are required.");
            if (!email.getText().isBlank() && !Ui.isEmail(email.getText().trim()))
                return fail("Invalid email address.");
            if (!phone.getText().isBlank() && !phone.getText().trim().matches("[0-9+ ]{8,15}"))
                return fail("Phone must contain 8 to 15 digits.");
            return true;
        }

        @Override protected Teacher createFromForm() {
            return new Teacher(DataStore.nextTeacherId(), firstName.getText().trim(), lastName.getText().trim(),
                    email.getText().trim(), subject.getText().trim(), phone.getText().trim());
        }

        @Override protected void applyFormTo(Teacher t) {
            t.firstNameProperty().set(firstName.getText().trim());
            t.lastNameProperty().set(lastName.getText().trim());
            t.subjectProperty().set(subject.getText().trim());
            t.emailProperty().set(email.getText().trim());
            t.phoneProperty().set(phone.getText().trim());
        }
    }

    // =====================================================================
    //  GRADES
    // =====================================================================

    static final class GradeView extends CrudView<Grade> {
        private final ComboBox<Student> student = new ComboBox<>(DataStore.students);
        private final ComboBox<String> subject = new ComboBox<>(FXCollections.observableArrayList(
                "Mathematics", "Physics", "Arabic", "French", "English", "History"));
        private final TextField score = new TextField();
        private final Label average = new Label();

        GradeView() {
            super(DataStore.grades);
            Ui.addColumn(table, "ID", 50, g -> new ReadOnlyObjectWrapper<Integer>(g.getId()));
            Ui.addColumn(table, "Student", 180, g -> g.getStudent().fullNameProperty());
            Ui.addColumn(table, "Subject", 120, g -> g.subjectProperty());
            Ui.addColumn(table, "Score (/20)", 90, g -> g.scoreProperty().asObject());
            Ui.addColumn(table, "Appreciation", 110,
                    g -> Bindings.createStringBinding(g::getAppreciation, g.scoreProperty()));

            subject.setEditable(true);
            score.setPromptText("0 - 20");
            // the student of an existing grade cannot be changed (delete + re-add instead)
            student.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNotNull());

            build("Grade management", Ui.form(
                    new String[]{"Student", "Subject", "Score /20"}, student, subject, score));

            average.setPadding(new Insets(8, 12, 8, 12));
            average.setStyle("-fx-font-weight:bold;");
            root.setBottom(average);

            // keep the average correct when a student (and so their grades) is deleted
            DataStore.grades.addListener((ListChangeListener<Grade>) c -> afterChange());
            afterChange();
        }

        private String subjectText() {
            String t = subject.getEditor().getText();
            return t == null ? "" : t.trim();
        }

        /** Returns the score if it is a valid number in [0, 20], otherwise null. */
        private Double parseScore() {
            try {
                double v = Double.parseDouble(score.getText().trim().replace(',', '.'));
                return (v >= 0 && v <= 20) ? v : null;
            } catch (NumberFormatException e) {
                return null;
            }
        }

        @Override protected String searchText(Grade g) {
            return g.getStudent().getFullName() + " " + g.getSubject() + " " + g.getAppreciation();
        }

        @Override protected void showInForm(Grade g) {
            student.setValue(g == null ? null : g.getStudent());
            subject.setValue(g == null ? null : g.getSubject());
            if (g == null) subject.getEditor().clear();
            score.setText(g == null ? "" : String.valueOf(g.getScore()));
        }

        @Override protected boolean validateForm() {
            if (student.getValue() == null) return fail("Choose a student.");
            if (subjectText().isEmpty()) return fail("Subject is required.");
            if (parseScore() == null) return fail("Score must be a number between 0 and 20.");
            return true;
        }

        @Override protected Grade createFromForm() {
            return new Grade(DataStore.nextGradeId(), student.getValue(), subjectText(), parseScore());
        }

        @Override protected void applyFormTo(Grade g) {
            g.subjectProperty().set(subjectText());
            g.scoreProperty().set(parseScore());
        }

        @Override protected void afterChange() {
            if (average == null) return;
            var visible = table.getItems();
            double avg = visible.stream().mapToDouble(Grade::getScore).average().orElse(0);
            average.setText(String.format("Grades shown: %d      Average: %.2f / 20", visible.size(), avg));
        }
    }
}
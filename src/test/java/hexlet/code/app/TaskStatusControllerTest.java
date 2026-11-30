package hexlet.code.app;

import hexlet.code.app.dto.taskStatus.TaskStatusCreateDTO;
import hexlet.code.app.dto.taskStatus.TaskStatusPatchDTO;
import hexlet.code.app.model.TaskStatus;
import hexlet.code.app.repository.LabelRepository;
import hexlet.code.app.repository.TaskRepository;
import hexlet.code.app.repository.TaskStatusRepository;
import hexlet.code.app.repository.UserRepository;
import hexlet.code.app.utils.JWTUtils;
import net.javacrumbs.jsonunit.assertj.JsonAssertions;
import org.assertj.core.api.AssertionsForClassTypes;
import org.instancio.Instancio;
import org.instancio.Select;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openapitools.jackson.nullable.JsonNullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
public class TaskStatusControllerTest extends TestInitializer {
	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private ObjectMapper objectMapper;
	@Autowired
	private TaskStatusRepository taskStatusRepository;
	@Autowired
	private UserRepository userRepository;
	@Autowired
	private TaskRepository taskRepository;
	@Autowired
	private LabelRepository labelRepository;
	@Autowired
	private JWTUtils jwtUtils;
	private TaskStatus testTaskStatus;
	private String token;

	@BeforeEach
	void setUp() {
		taskRepository.deleteAll();
		taskStatusRepository.deleteAll();
		userRepository.deleteAll();
		labelRepository.deleteAll();

		super.build();

		testTaskStatus = Instancio
			.of(TaskStatus.class)
		 .ignore(Select.field(TaskStatus::getId))
		 .supply(Select.field(TaskStatus::getName), () -> "Test status")
		 .supply(Select.field(TaskStatus::getSlug), () -> "test_status")
		 .create();

		testTaskStatus = taskStatusRepository.save(testTaskStatus);
		var testUser = userRepository.findByEmail("hexlet@example.com").get();
		token = jwtUtils.generateToken(testUser.getUsername());
	}

	@Test
	public void testIndex() throws Exception {
		var result = mockMvc
			.perform(MockMvcRequestBuilders.get("/api/task_statuses"))
		 .andExpect(MockMvcResultMatchers.status().isOk())
		 .andReturn();
		var body = result.getResponse().getContentAsString();
		// Проверяем, что вообще получаем JSON типа [{Данные1}, {Данные2}]
		JsonAssertions.assertThatJson(body).isArray();
		JsonAssertions.assertThatJson(body).isArray().hasSize(6);

		var rootNode = objectMapper.readTree(body);
		boolean taskStatusFound = false;
		for (var taskStatusNode : rootNode) {
			if (taskStatusNode.get("name").asString().equals(testTaskStatus.getName())) {
				taskStatusFound = true;
				AssertionsForClassTypes
					.assertThat(taskStatusNode.get("slug").asString())
				 .isEqualTo(testTaskStatus.getSlug());
			}
		}
		AssertionsForClassTypes.assertThat(taskStatusFound).isTrue();
	}

	@Test
	public void testCreate() throws Exception {
		var dto = new TaskStatusCreateDTO();
		dto.setName(testTaskStatus.getName());
		dto.setSlug(testTaskStatus.getSlug());

		var request = MockMvcRequestBuilders
			.post("/api/task_statuses")
		 .contentType(MediaType.APPLICATION_JSON)
		 .headers(httpHeaders -> httpHeaders.add("Authorization", "Bearer " + token))
		 .content(objectMapper.writeValueAsString(dto));

		mockMvc.perform(request).andExpect(MockMvcResultMatchers.status().isConflict()).andReturn();

		dto.setSlug("test_status2");
		var request2 = MockMvcRequestBuilders
			.post("/api/task_statuses")
		 .contentType(MediaType.APPLICATION_JSON)
		 .headers(httpHeaders -> httpHeaders.add("Authorization", "Bearer " + token))
		 .content(objectMapper.writeValueAsString(dto));

		mockMvc.perform(request2).andExpect(MockMvcResultMatchers.status().isCreated()).andReturn();
		var savedTaskStatus = taskStatusRepository.findBySlug(dto.getSlug()).get();
		AssertionsForClassTypes.assertThat(savedTaskStatus).isNotNull();
		AssertionsForClassTypes
			.assertThat(savedTaskStatus.getName())
		 .isEqualTo(testTaskStatus.getName())
		 .isEqualTo(dto.getName());
	}

	@Test
	public void testUpdate() throws Exception {
		var dto = new TaskStatusPatchDTO();
		dto.setName(JsonNullable.of(testTaskStatus.getName()));
		dto.setSlug(JsonNullable.of(testTaskStatus.getSlug()));

		var request = MockMvcRequestBuilders
			.patch("/api/task_statuses/" + testTaskStatus.getId())
		 .contentType(MediaType.APPLICATION_JSON)
		 .headers(httpHeaders -> httpHeaders.add("Authorization", "Bearer " + token))
		 .content(objectMapper.writeValueAsString(dto));

		mockMvc.perform(request).andExpect(MockMvcResultMatchers.status().isOk()).andReturn();

		var newTaskStatus = taskStatusRepository.findById(testTaskStatus.getId()).get();
		AssertionsForClassTypes
			.assertThat(newTaskStatus.getName())
		 .isEqualTo(dto.getName().get())
		 .isEqualTo(testTaskStatus.getName());

		AssertionsForClassTypes
			.assertThat(newTaskStatus.getSlug())
		 .isEqualTo(dto.getSlug().get())
		 .isEqualTo(testTaskStatus.getSlug());
	}

	@Test
	public void testShow() throws Exception {
		var request = MockMvcRequestBuilders
			.get("/api/task_statuses/" + testTaskStatus.getId())
		 .contentType(MediaType.APPLICATION_JSON);

		var result = mockMvc.perform(request).andExpect(MockMvcResultMatchers.status().isOk()).andReturn();
		var body = result.getResponse().getContentAsString();
		JsonAssertions
			.assertThatJson(body)
		 .and(v -> v.node("name").isEqualTo(testTaskStatus.getName()), v -> v
		 	.node("slug")
		  .isEqualTo(testTaskStatus.getSlug()));
	}

	@Test
	public void testDelete() throws Exception {
		var request = MockMvcRequestBuilders
			.delete("/api/task_statuses/" + testTaskStatus.getId())
		 .contentType(MediaType.APPLICATION_JSON)
		 .headers(httpHeaders -> httpHeaders.add("Authorization", "Bearer " + token))
		 .content(objectMapper.writeValueAsString(testTaskStatus.getId()));

		mockMvc.perform(request).andExpect(MockMvcResultMatchers.status().isNoContent()).andReturn();
		AssertionsForClassTypes.assertThat(taskStatusRepository.existsById(testTaskStatus.getId())).isFalse();

		var request2 = MockMvcRequestBuilders
			.delete("/api/task_statuses/" + testTaskStatus.getId())
		 .contentType(MediaType.APPLICATION_JSON)
		 .headers(httpHeaders -> httpHeaders.add("Authorization", "Bearer " + token))
		 .content(objectMapper.writeValueAsString(testTaskStatus.getId()));

		mockMvc.perform(request2).andExpect(MockMvcResultMatchers.status().isNotFound()).andReturn();
	}
}

package hexlet.code.app;

import hexlet.code.app.dto.user.UserAuthDTO;
import hexlet.code.app.dto.user.UserCreateDTO;
import hexlet.code.app.dto.user.UserPatchDTO;
import hexlet.code.app.model.User;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
public class UserControllerTest extends TestInitializer {
	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private ObjectMapper objectMapper;
	@Autowired
	private UserRepository userRepository;
	@Autowired
	private PasswordEncoder passwordEncoder;
	@Autowired
	private JWTUtils jwtUtils;
	@Autowired
	private TaskRepository taskRepository;
	@Autowired
	private TaskStatusRepository taskStatusRepository;
	@Autowired
	private LabelRepository labelRepository;
	private User testUser;
	private String token;

	@BeforeEach
	void setUp() throws Exception {
		taskRepository.deleteAll();
		taskStatusRepository.deleteAll();
		userRepository.deleteAll();
		labelRepository.deleteAll();

		super.build();

		testUser = Instancio
			.of(User.class)
		 .ignore(Select.field(User::getId))
		 .supply(Select.field(User::getEmail), () -> "example@hotmail.com")
		 .supply(Select.field(User::getFirstName), () -> "John")
		 .supply(Select.field(User::getLastName), () -> "Doe")
		 .supply(Select.field(User::getPasswordDigest), () -> passwordEncoder.encode("1234567890a"))
		 .create();

		testUser = userRepository.save(testUser);
		token = jwtUtils.generateToken(testUser.getUsername());
	}

	@Test
	public void testIndex() throws Exception {
		var request = MockMvcRequestBuilders
			.get("/api/users")
		 .contentType(MediaType.APPLICATION_JSON)
		 .headers(headers -> headers.add("Authorization", "Bearer " + token));

		var result = mockMvc.perform(request).andExpect(MockMvcResultMatchers.status().isOk()).andReturn();
		var body = result.getResponse().getContentAsString();
		// Проверка на то, что мы вообще получаем Json
		JsonAssertions.assertThatJson(body).isArray();
		// поиск testUser и проверка его
		var rootNode = objectMapper.readTree(body);
		boolean userFound = false;
		for (var userNode : rootNode) {
			if (userNode.get("email").asString().equals(testUser.getEmail())) {
				userFound = true;
				AssertionsForClassTypes
					.assertThat(userNode.get("firstName").asString())
				 .isEqualTo(testUser.getFirstName());
				AssertionsForClassTypes
					.assertThat(userNode.get("lastName").asString())
				 .isEqualTo(testUser.getLastName());
			}
		}
		AssertionsForClassTypes.assertThat(userFound).isTrue();
	}

	@Test
	public void testCreate() throws Exception {
		var dto = new UserCreateDTO();
		dto.setEmail(testUser.getEmail());
		dto.setFirstName(testUser.getFirstName());
		dto.setLastName(testUser.getLastName());
		dto.setPassword("1234567890a");

		var request = MockMvcRequestBuilders
			.post("/api/users")
		 .contentType(MediaType.APPLICATION_JSON)
		 .content(objectMapper.writeValueAsString(dto));

		mockMvc.perform(request).andExpect(MockMvcResultMatchers.status().isConflict()).andReturn();
		// Мы меняем только почту, однако если нужны будут другие проверки уникальности,
		// надо будет менять и другие значения.
		dto.setEmail("example2@hotmail.com");
		var request2 = MockMvcRequestBuilders
			.post("/api/users")
		 .contentType(MediaType.APPLICATION_JSON)
		 .content(objectMapper.writeValueAsString(dto));

		mockMvc.perform(request2).andExpect(MockMvcResultMatchers.status().isCreated()).andReturn();
		var savedUser = userRepository.findByEmail(dto.getEmail()).get();
		AssertionsForClassTypes.assertThat(savedUser).isNotNull();
		AssertionsForClassTypes.assertThat(savedUser.getEmail()).isEqualTo(dto.getEmail());

		AssertionsForClassTypes.assertThat(savedUser.getPasswordDigest()).isNotEqualTo(dto.getPassword());
		AssertionsForClassTypes
			.assertThat(passwordEncoder.matches(dto.getPassword(), savedUser.getPasswordDigest()))
		 .isTrue();
	}

	@Test
	public void testUpdate() throws Exception {
		var dto = new UserPatchDTO();
		// обновляем всё, хотя можно частично
		// Данный Email уже занят
		dto.setEmail(JsonNullable.of("hexlet@example.com"));
		// Не обязательные данные, но в случае чего можно просто менять Patch на Put и всё не сломается
		dto.setFirstName(JsonNullable.of(testUser.getFirstName()));
		dto.setLastName(JsonNullable.of(testUser.getLastName()));
		// ещё мы хотим поменять пароль
		dto.setPassword(JsonNullable.of("newPassword12345"));

		var request = MockMvcRequestBuilders
			.patch("/api/users/" + testUser.getId())
		 .headers(headers -> headers.add("Authorization", "Bearer " + token))
		 .contentType(MediaType.APPLICATION_JSON)
		 .content(objectMapper.writeValueAsString(dto));

		mockMvc.perform(request).andExpect(MockMvcResultMatchers.status().isConflict()).andReturn();

		dto.setEmail(JsonNullable.of("hexlet123@example.com"));
		var request2 = MockMvcRequestBuilders
			.patch("/api/users/" + testUser.getId())
		 .headers(headers -> headers.add("Authorization", "Bearer " + token))
		 .contentType(MediaType.APPLICATION_JSON)
		 .content(objectMapper.writeValueAsString(dto));

		mockMvc.perform(request2).andExpect(MockMvcResultMatchers.status().isOk()).andReturn();

		var newTestUser = userRepository.findById(testUser.getId()).get();
		AssertionsForClassTypes.assertThat(newTestUser.getEmail()).isEqualTo(dto.getEmail().get());
		AssertionsForClassTypes
			.assertThat(passwordEncoder.matches(dto.getPassword().get(), newTestUser.getPasswordDigest()))
		 .isTrue();
	}

	@Test
	public void testShow() throws Exception {
		var request = MockMvcRequestBuilders
			.get("/api/users/" + testUser.getId())
		 .contentType(MediaType.APPLICATION_JSON)
		 .headers(headers -> headers.add("Authorization", "Bearer " + token));

		var result = mockMvc.perform(request).andExpect(MockMvcResultMatchers.status().isOk()).andReturn();
		var body = result.getResponse().getContentAsString();
		JsonAssertions
			.assertThatJson(body)
		 .and(v -> v.node("email").isEqualTo(testUser.getEmail()), v -> v
		 	.node("firstName")
		  .isEqualTo(testUser.getFirstName()), v -> v.node("lastName").isEqualTo(testUser.getLastName()));
	}

	@Test
	public void testDelete() throws Exception {
		var request = MockMvcRequestBuilders
			.delete("/api/users/" + testUser.getId())
		 .contentType(MediaType.APPLICATION_JSON)
		 .headers(headers -> headers.add("Authorization", "Bearer " + token))
		 .content(objectMapper.writeValueAsString(testUser));

		mockMvc.perform(request).andExpect(MockMvcResultMatchers.status().isNoContent()).andReturn();
		AssertionsForClassTypes.assertThat(userRepository.existsById(testUser.getId())).isFalse();

		mockMvc.perform(request).andExpect(MockMvcResultMatchers.status().isNotFound()).andReturn();
	}

	@Test
	public void testLogin() throws Exception {
		var auth = new UserAuthDTO();
		auth.setEmail(testUser.getEmail());
		auth.setPassword("anotherPassword");

		var request = MockMvcRequestBuilders
			.post("/api/login")
		 .contentType(MediaType.APPLICATION_JSON)
		 .content(objectMapper.writeValueAsString(auth));

		mockMvc.perform(request).andExpect(MockMvcResultMatchers.status().isUnauthorized()).andReturn();

		auth.setPassword("1234567890a");

		request = MockMvcRequestBuilders
			.post("/api/login")
		 .contentType(MediaType.APPLICATION_JSON)
		 .content(objectMapper.writeValueAsString(auth));

		mockMvc.perform(request).andExpect(MockMvcResultMatchers.status().isOk()).andReturn();
	}

	@Test
	public void testWrongUser() throws Exception {
		var user = new UserCreateDTO();
		user.setEmail("It`s not email");
		user.setPassword("pa");

		var request = MockMvcRequestBuilders
				.post("/api/users")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(user));

		mockMvc.perform(request).andExpect(MockMvcResultMatchers.status().isBadRequest()).andReturn();
	}

	@Test
	public void testTryToDeleteAnotherUser() throws Exception {
		var request = MockMvcRequestBuilders
				.delete("/api/users/" + 1L)
				.contentType(MediaType.APPLICATION_JSON)
				.headers(headers -> headers.add("Authorization", "Bearer " + token));

		mockMvc.perform(request).andExpect(MockMvcResultMatchers.status().isForbidden()).andReturn();
	}

	@Test
	public void testTrySomeWithoutLogin() throws Exception {
		var request = MockMvcRequestBuilders
				.get("/api/users")
				.contentType(MediaType.APPLICATION_JSON);

		mockMvc.perform(request).andExpect(MockMvcResultMatchers.status().isUnauthorized()).andReturn();

		request = MockMvcRequestBuilders
				.delete("/api/users/" + testUser.getId())
				.contentType(MediaType.APPLICATION_JSON);

		mockMvc.perform(request).andExpect(MockMvcResultMatchers.status().isUnauthorized()).andReturn();
		AssertionsForClassTypes.assertThat(userRepository.existsById(testUser.getId())).isTrue();

		var user = new UserPatchDTO();
		user.setFirstName(JsonNullable.of("Oleg"));

		request = MockMvcRequestBuilders
				.patch(String.format("/api/users/%s", testUser.getId()))
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(user));

		mockMvc.perform(request).andExpect(MockMvcResultMatchers.status().isUnauthorized()).andReturn();
	}
}

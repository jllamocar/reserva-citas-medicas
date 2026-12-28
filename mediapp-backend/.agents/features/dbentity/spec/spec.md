# DB Entities - JPA model generated from the diagram

| | |
| --- | --- |
| **Status** | Implemented |
| **Date** | 2026-10-15 |
| **Scope** | `mediapp-backend` |
| **Affects** | `com.mitocode.model.*`, generated  `.agents/features/dbentity/resources/sql_output/schema-backup.sql` |
| **Reference** | `.agents/features/dbentity/resources/db_diagram.png` (source of truth for tables and relationships) |


> Specification only. Part 2 is written after the implementation.

---

# Part 1 - Specification
## Problem
El paquete `com.mitocode.model` solo contiene `Exam`, `Specialty` y `Medic`. El diagrama
`db_diagram.png` define 12 tablas (`exam`, `specialty`, `medic`, `patient`, `consult`,
`consult_detail`, `consult_exam`, `user`, `role`, `menu`, `user_role`, `menu_role`), por lo que
la base de datos generada por Hibernate está incompleta.

## Goal
Crear las entidades JPA que faltan para que Hibernate (`spring.jpa.hibernate.ddl-auto: update`)
genere el esquema completo del diagrama, y dejar un script SQL de respaldo con el DDL equivalente.

## Scope
**Incluido**
- Entidades nuevas en `com.mitocode.model`: `Patient`, `Consult`, `ConsultDetail`, `ConsultExam`,
  `ConsultExamPK`, `User`, `Role`, `Menu`.
- Tablas de unión `user_role` y `menu_role` mapeadas con `@ManyToMany` + `@JoinTable` (sin entidad propia).
- Script `.agents/features/dbentity/resources/sql_output/schema-backup.sql`.

**Excluido**
- Repositorios, servicios, controladores, DTOs y seguridad (Spring Security).
- Cambios en `Exam`, `Specialty` y `Medic` (ya existen y coinciden con el diagrama).
- Cambios en `application.yaml` o `pom.xml`.

## Rules
Tomadas de `Medic.java`, `Exam.java` y `CLAUDE.md`:

1. Anotaciones de clase: `@Data`, `@AllArgsConstructor`, `@NoArgsConstructor`,
   `@EqualsAndHashCode(onlyExplicitlyIncluded = true)`, `@Entity`.
2. PK: `Integer id<Entity>` con `@Id`, `@GeneratedValue(strategy = GenerationType.IDENTITY)` y
   `@EqualsAndHashCode.Include` (único campo incluido).
3. FK: `@ManyToOne` + `@JoinColumn(name = "id_<ref>", nullable = false, foreignKey = @ForeignKey(name = "fk_<table>_<ref>"))`.
4. Campos en camelCase; la estrategia de nombres por defecto de Spring Boot genera snake_case
   (`firstName` → `first_name`, `consultDate` → `consult_date`), coincidiendo con el diagrama.
5. Todo `String` lleva `@Column(nullable = ..., length = ...)` explícito.
6. `user` es palabra reservada en PostgreSQL: la entidad `User` usa `@Table(name = "user_data")`
   (única desviación respecto al diagrama).
7. Importar `jakarta.persistence.*`; fechas con `java.time.LocalDateTime`.
8. Comentarios en español, como el resto del proyecto.

## Entity Model

### Relaciones
```
specialty 1 ──< N medic
medic     1 ──< N consult
patient   1 ──< N consult
user      1 ──< N consult
consult   1 ──< N consult_detail
consult   N >──< N exam    (consult_exam, entidad con PK compuesta)
user      N >──< N role    (user_role, @JoinTable en User)
menu      N >──< N role    (menu_role, @JoinTable en Menu)
```

### Existentes (sin cambios)
| Entidad | Tabla | Campos |
| --- | --- | --- |
| `Exam` | `exam` | idExam, name(50), description(150) |
| `Specialty` | `specialty` | idSpecialty, name(50), description(150) |
| `Medic` | `medic` | idMedic, specialty → `fk_medic_specialty`, firstName(70), lastName(70), cmp(12), photoUrl(250, null) |

### `Patient` → `patient`
| Campo | Tipo Java | Columna | Restricciones |
| --- | --- | --- | --- |
| idPatient | Integer | id_patient | PK, IDENTITY |
| firstName | String | first_name | not null, 70 |
| lastName | String | last_name | not null, 70 |
| dni | String | dni | not null, 8 |
| address | String | address | null, 150 |
| phone | String | phone | not null, 9 |
| email | String | email | null, 55 |

### `Consult` → `consult`
| Campo | Tipo Java | Columna | Restricciones |
| --- | --- | --- | --- |
| idConsult | Integer | id_consult | PK, IDENTITY |
| patient | Patient | id_patient | `@ManyToOne`, not null, `fk_consult_patient` |
| user | User | id_user | `@ManyToOne`, not null, `fk_consult_user` |
| medic | Medic | id_medic | `@ManyToOne`, not null, `fk_consult_medic` |
| numConsult | String | num_consult | not null, 3 |
| consultDate | LocalDateTime | consult_date | not null |
| details | List&lt;ConsultDetail&gt; | — | `@OneToMany(mappedBy = "consult", cascade = CascadeType.ALL, orphanRemoval = true)`, `@JsonManagedReference` |

### `ConsultDetail` → `consult_detail`
| Campo | Tipo Java | Columna | Restricciones |
| --- | --- | --- | --- |
| idDetail | Integer | id_detail | PK, IDENTITY |
| consult | Consult | id_consult | `@ManyToOne`, not null, `fk_consult_detail_consult`, `@JsonBackReference` |
| diagnosis | String | diagnosis | not null, 70 |
| treatment | String | treatment | not null, 300 |

> `@JsonManagedReference` / `@JsonBackReference` evitan la recursión infinita al serializar a JSON.

### `ConsultExam` → `consult_exam` (PK compuesta)
| Campo | Tipo Java | Columna | Restricciones |
| --- | --- | --- | --- |
| consult | Consult | id_consult | `@Id`, `@ManyToOne`, not null, `fk_consult_exam_consult` |
| exam | Exam | id_exam | `@Id`, `@ManyToOne`, not null, `fk_consult_exam_exam` |

- `ConsultExam` usa `@IdClass(ConsultExamPK.class)`.
- `ConsultExamPK`: clase `implements Serializable` con campos `Consult consult` y `Exam exam`,
  `@NoArgsConstructor`, `@AllArgsConstructor` y `@EqualsAndHashCode` sobre ambos campos.
- Excepción a la regla 2: en ambas clases los dos campos forman la identidad.

### `User` → `user_data`
| Campo | Tipo Java | Columna | Restricciones |
| --- | --- | --- | --- |
| idUser | Integer | id_user | PK, IDENTITY |
| name | String | name | not null, unique, 60 |
| password | String | password | not null, 60 (hash BCrypt) |
| enabled | boolean | enabled | not null |
| roles | List&lt;Role&gt; | — | `@ManyToMany(fetch = FetchType.EAGER)` + `@JoinTable(name = "user_role", joinColumns = @JoinColumn(name = "id_user"), inverseJoinColumns = @JoinColumn(name = "id_role"))` |

### `Role` → `role`
| Campo | Tipo Java | Columna | Restricciones |
| --- | --- | --- | --- |
| idRole | Integer | id_role | PK, IDENTITY |
| name | String | name | not null, 20 |
| description | String | description | not null, 150 |

### `Menu` → `menu`
| Campo | Tipo Java | Columna | Restricciones |
| --- | --- | --- | --- |
| idMenu | Integer | id_menu | PK, IDENTITY |
| icon | String | icon | not null, 20 |
| name | String | name | not null, 20 |
| url | String | url | not null, 50 |
| roles | List&lt;Role&gt; | — | `@ManyToMany` + `@JoinTable(name = "menu_role", joinColumns = @JoinColumn(name = "id_menu"), inverseJoinColumns = @JoinColumn(name = "id_role"))` |

## SQL Backup Script
Archivo: `.agents/features/dbentity/resources/sql_output/schema-backup.sql`

- DDL PostgreSQL escrito a mano, equivalente a lo que genera Hibernate.
- `CREATE TABLE` en orden de dependencias: `specialty`, `exam`, `patient`, `role`, `menu`,
  `user_data`, `medic`, `consult`, `consult_detail`, `consult_exam`, `user_role`, `menu_role`.
- PKs simples con `integer GENERATED BY DEFAULT AS IDENTITY`.
- PKs compuestas en `consult_exam (id_consult, id_exam)`, `user_role (id_user, id_role)` y
  `menu_role (id_menu, id_role)`.
- FKs con los mismos nombres `fk_*` definidos en las entidades.
- Longitudes y `NOT NULL` idénticos a la sección Entity Model.
- Se contrasta con el esquema creado por Hibernate al arrancar; no se modifica `application.yaml`.

## Acceptance Criteria
- [x] Existen `Patient`, `Consult`, `ConsultDetail`, `ConsultExam`, `ConsultExamPK`, `User`, `Role` y `Menu` en `com.mitocode.model`, cumpliendo las Rules.
- [x] `./mvnw clean package -DskipTests` compila sin errores.
- [x] `./mvnw spring-boot:run` arranca y crea las 12 tablas (`user` como `user_data`) con los nombres de FK definidos.
- [x] `schema-backup.sql` existe y coincide con el esquema generado.
- [x] Part 2 de este spec se completa tras la implementación.

# Part 2 - Implementation Notes

## Archivos creados
- `src/main/java/com/mitocode/model/`: `Patient`, `Consult`, `ConsultDetail`, `ConsultExam`, `ConsultExamPK`, `User`, `Role`, `Menu`.
- `.agents/features/dbentity/resources/sql_output/schema-backup.sql`.

## Decisiones y diferencias con la Part 1
- `ConsultExamPK` declara `Integer consult` e `Integer exam` (tipo de la PK de la entidad referenciada), como exige JPA para identidades derivadas con `@IdClass` + `@Id @ManyToOne`.
- Las FKs de las tablas de unión también tienen nombre: `fk_user_role_user`, `fk_user_role_role`, `fk_menu_role_menu`, `fk_menu_role_role`.
- `user_role` y `menu_role` **no** tienen PK compuesta: Hibernate no la genera para un `List` en `@ManyToMany`. El script refleja lo que Hibernate crea realmente.
- La restricción unique de `user_data.name` usa el nombre generado por Hibernate (`UKoj8aadf6iha7ixj3q7p36x4fu`).

## Verificación
- `./mvnw clean package -DskipTests`: compila sin errores.
- `./mvnw test -Dtest=MediappBackendApplicationTests -Dspring.jpa.show-sql=true`: el contexto arranca contra Supabase y Hibernate crea `consult`, `consult_detail`, `consult_exam`, `menu`, `menu_role`, `patient`, `role`, `user_data`, `user_role` (las demás ya existían), con todas las FKs `fk_*` definidas.
- `schema-backup.sql` se contrastó con el DDL impreso por Hibernate (columnas, longitudes, `NOT NULL`, PKs y FKs).
- Re-verificación (2026-10-15, agente `writer-backend-code`): las 8 entidades coinciden con la Part 1 y con `db_diagram.png`; `./mvnw clean package -DskipTests` → BUILD SUCCESS; `./mvnw test` → Tests run: 1, Failures: 0, Errors: 0 (contexto arranca contra la BD). Sin cambios de código necesarios.

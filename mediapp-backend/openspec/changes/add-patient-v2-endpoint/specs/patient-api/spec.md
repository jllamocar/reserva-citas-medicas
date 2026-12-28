# Spec Delta

## Purpose

Defines the versioned HTTP contract (`/v2/patients`) that clients use to create, read, update and delete patients in the medical appointments system.

## ADDED Requirements

### Requirement: List patients
The system SHALL expose `GET /v2/patients`. It returns `200 OK` with a JSON array of all patients. Each item has `idPatient`, `firstName`, `lastName`, `dni`, `address`, `phone` and `email`. Null fields are left out of the JSON.

#### Scenario: Patients exist
- **WHEN** a client sends `GET /v2/patients` and patients are stored
- **THEN** the response is `200 OK` with a JSON array that contains every stored patient

#### Scenario: No patients
- **WHEN** a client sends `GET /v2/patients` and no patients are stored
- **THEN** the response is `200 OK` with an empty JSON array `[]`

### Requirement: Get patient by id
The system SHALL expose `GET /v2/patients/{id}`. It returns `200 OK` with the matching patient, or `404 Not Found` with an error body when no patient has that id.

#### Scenario: Existing patient
- **WHEN** a client sends `GET /v2/patients/1` and patient 1 exists
- **THEN** the response is `200 OK` with that patient's JSON, including `idPatient: 1`

#### Scenario: Unknown patient
- **WHEN** a client sends `GET /v2/patients/999` and no patient 999 exists
- **THEN** the response is `404 Not Found` with an error body whose message contains `ID NOT FOUND: 999`

### Requirement: Create patient
The system SHALL expose `POST /v2/patients`. It accepts a patient JSON body and stores a new patient, ignoring any `idPatient` the client sends. It returns `201 Created` with an empty body and a `Location` header pointing to `/v2/patients/{newId}`.

#### Scenario: Valid patient is created
- **WHEN** a client sends `POST /v2/patients` with a valid body
- **THEN** the response is `201 Created`, the `Location` header ends with `/v2/patients/{newId}`, and the body is empty

#### Scenario: Client-supplied id is ignored
- **WHEN** a client sends `POST /v2/patients` with a valid body that includes the `idPatient` of an existing patient
- **THEN** a new patient is created with a new id, and the existing patient is not overwritten

### Requirement: Update patient
The system SHALL expose `PUT /v2/patients/{id}`. It replaces the patient with the given id using the request body and returns `200 OK` with the updated patient. The path id is used, not any `idPatient` in the body. It returns `404 Not Found` when the patient does not exist.

#### Scenario: Existing patient is updated
- **WHEN** a client sends `PUT /v2/patients/1` with a valid body and patient 1 exists
- **THEN** the response is `200 OK` with the updated patient JSON, and its `idPatient` is `1`

#### Scenario: Body id differs from path id
- **WHEN** a client sends `PUT /v2/patients/1` with a valid body containing `idPatient: 2`
- **THEN** patient 1 is updated and patient 2 is not changed

#### Scenario: Unknown patient
- **WHEN** a client sends `PUT /v2/patients/999` with a valid body and no patient 999 exists
- **THEN** the response is `404 Not Found` with an error body

### Requirement: Delete patient
The system SHALL expose `DELETE /v2/patients/{id}`. It removes the patient and returns `204 No Content`. It returns `404 Not Found` when the patient does not exist.

#### Scenario: Existing patient is deleted
- **WHEN** a client sends `DELETE /v2/patients/1` and patient 1 exists
- **THEN** the response is `204 No Content`, and a later `GET /v2/patients/1` returns `404 Not Found`

#### Scenario: Unknown patient
- **WHEN** a client sends `DELETE /v2/patients/999` and no patient 999 exists
- **THEN** the response is `404 Not Found` with an error body

#### Scenario: Patient referenced by other records
- **WHEN** a client deletes a patient that is still referenced by a consult
- **THEN** the response is `409 Conflict` with the message `DATA INTEGRITY VIOLATION`

### Requirement: Validate patient payload
The system SHALL validate the body on create and update. `firstName` and `lastName` are required (3 to 70 characters). `dni` is required (exactly 8 characters). `phone` is required (exactly 9 characters). `address` is at most 150 characters. `email`, if given, must be a valid email of at most 55 characters. An invalid body returns `400 Bad Request`.

#### Scenario: Missing required field
- **WHEN** a client sends `POST /v2/patients` without `firstName`
- **THEN** the response is `400 Bad Request` with an error body whose message names `firstName`, and no patient is stored

#### Scenario: Invalid field length on update
- **WHEN** a client sends `PUT /v2/patients/1` with a `dni` of 7 characters
- **THEN** the response is `400 Bad Request` with an error body whose message names `dni`, and the patient is not changed

#### Scenario: Invalid email
- **WHEN** a client sends `POST /v2/patients` with `email` set to `not-an-email`
- **THEN** the response is `400 Bad Request` with an error body whose message names `email`

### Requirement: v1 API unaffected
Adding `/v2/patients` SHALL NOT change the behavior of any `/v1/patients` endpoint.

#### Scenario: v1 still served
- **WHEN** a client sends `GET /v1/patients` after this change
- **THEN** the response is the same as before the change

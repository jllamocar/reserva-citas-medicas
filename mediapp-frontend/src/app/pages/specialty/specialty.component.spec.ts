import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component } from '@angular/core';
import { provideLocationMocks } from '@angular/common/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MATERIAL_ANIMATIONS } from '@angular/material/core';
import { MatDialog } from '@angular/material/dialog';
import { Specialty } from '../../model/specialty';
import { provideRouter, Router, RouterOutlet } from '@angular/router';
import { routes } from '../../app.routes';

const URL = 'http://localhost:8080/v1/specialties';

const rows = (): Specialty[] => [
  { idSpecialty: 1, nameSpecialty: 'Cardiology', descriptionSpecialty: 'Heart' },
  { idSpecialty: 2, nameSpecialty: 'Pediatrics', descriptionSpecialty: 'Children' },
  { idSpecialty: 3, nameSpecialty: 'Dermatology', descriptionSpecialty: 'Skin' },
  { idSpecialty: 4, nameSpecialty: 'Allergology', descriptionSpecialty: 'Allergies' }
];

@Component({ imports: [RouterOutlet], template: '<router-outlet></router-outlet>' })
class TestHost {}

describe('SpecialtyComponent', () => {
  let fixture: ComponentFixture<TestHost>;
  let http: HttpTestingController;
  let dialog: MatDialog;
  let router: Router;

  const host = () => fixture.nativeElement as HTMLElement;
  const overlay = () => document.querySelector('.cdk-overlay-container') as HTMLElement;
  const dataRows = () => Array.from(host().querySelectorAll('tr.mat-mdc-row:not(.mat-mdc-no-data-row)'));
  const firstCells = () => dataRows().map(row => row.querySelector('td')?.textContent?.trim());
  const button = (root: HTMLElement, text: string) =>
    Array.from(root.querySelectorAll('button')).find(b => b.textContent?.includes(text)) as HTMLButtonElement;
  const type = (input: HTMLInputElement, value: string) => {
    input.value = value;
    input.dispatchEvent(new Event('input', { bubbles: true }));
  };
  const stable = async () => {
    // whenStable no sirve aqui: httpResource cuenta como tarea pendiente hasta que el test hace flush
    // Dos pasadas: el paginador recibe el total en una microtarea posterior al render de las filas
    for (let pass = 0; pass < 2; pass++) {
      TestBed.tick();
      await new Promise(resolve => setTimeout(resolve));
    }
    TestBed.tick();
  };

  const load = async (data: Specialty[] = rows()) => {
    http.expectOne(URL).flush(data);
    await stable();
  };

  const editForm = () => host().querySelector('app-specialty-edit') as HTMLElement;
  const editInputs = () => Array.from(editForm().querySelectorAll('input')) as HTMLInputElement[];
  const submitForm = async () => {
    editForm().querySelector('form')!.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
    await stable();
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [TestHost],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter(routes),
        provideLocationMocks(),
        // Sin animaciones el dialogo se cierra de inmediato
        { provide: MATERIAL_ANIMATIONS, useValue: { animationsDisabled: true } }
      ]
    }).compileComponents();

    http = TestBed.inject(HttpTestingController);
    dialog = TestBed.inject(MatDialog);
    router = TestBed.inject(Router);
    fixture = TestBed.createComponent(TestHost);
    await router.navigateByUrl('/pages/specialty');
    await stable();
  });

  afterEach(async () => {
    dialog.closeAll();
    await stable();
    http.verify();
  });

  it('lists specialties with the DTO fields and paginates', async () => {
    await load();

    expect(firstCells()).toEqual(['1', '2', '3']);
    expect(dataRows()[0].textContent).toContain('Cardiology');
    expect(dataRows()[0].textContent).toContain('Heart');
    expect(host().querySelector('.mat-mdc-paginator-range-label')?.textContent).toContain('1 – 3 of 4');
  });

  it('filters the rows', async () => {
    await load();

    type(host().querySelector('input[matInput]') as HTMLInputElement, '  DERMA ');
    await stable();

    expect(firstCells()).toEqual(['3']);
  });

  it('sorts by name', async () => {
    await load();

    (host().querySelector('th.mat-column-nameSpecialty .mat-sort-header-container') as HTMLElement).click();
    await stable();

    expect(firstCells()).toEqual(['4', '1', '3']);
  });

  it('creates from the new route, posts the DTO fields and refreshes the list', async () => {
    await load();

    (host().querySelector('button[aria-label="New specialty"]') as HTMLElement).click();
    await stable();

    expect(router.url).toBe('/pages/specialty/new');
    expect(dialog.openDialogs.length).toBe(0);
    expect(button(editForm(), 'OK').disabled).toBe(true);

    const [, name, description] = editInputs();
    type(name, 'Neurology');
    type(description, 'Nervous system');
    await stable();
    expect(button(editForm(), 'OK').disabled).toBe(false);

    await submitForm();

    const post = http.expectOne({ method: 'POST', url: URL });
    expect(post.request.body).toEqual({ idSpecialty: null, nameSpecialty: 'Neurology', descriptionSpecialty: 'Nervous system' });
    post.flush(null, { status: 201, statusText: 'Created' });
    await stable();

    expect(router.url).toBe('/pages/specialty');
    expect(editForm()).toBeNull();
    await load([...rows(), { idSpecialty: 5, nameSpecialty: 'Neurology', descriptionSpecialty: 'Nervous system' }]);
    expect(host().querySelector('.mat-mdc-paginator-range-label')?.textContent).toContain('of 5');
  });

  it('edits through the edit/:id route without a dialog, loading the row by id and refreshing the list', async () => {
    await load();

    button(dataRows()[1] as HTMLElement, 'Edit').click();
    await stable();

    expect(router.url).toBe('/pages/specialty/edit/2');
    expect(dialog.openDialogs.length).toBe(0);

    http.expectOne(`${URL}/2`).flush(rows()[1]);
    await stable();

    const [id, name, description] = editInputs();
    expect(id.disabled).toBe(true);
    expect(name.value).toBe('Pediatrics');
    expect(description.value).toBe('Children');

    type(name, 'Pediatrics II');
    await stable();
    await submitForm();

    const put = http.expectOne({ method: 'PUT', url: `${URL}/2` });
    expect(put.request.body).toEqual({ idSpecialty: 2, nameSpecialty: 'Pediatrics II', descriptionSpecialty: 'Children' });
    put.flush(put.request.body);
    await stable();

    expect(router.url).toBe('/pages/specialty');
    expect(editForm()).toBeNull();
    await load();
  });

  it('does not submit empty, blank or too long values', async () => {
    await load();

    (host().querySelector('button[aria-label="New specialty"]') as HTMLElement).click();
    await stable();

    const [, name, description] = editInputs();

    for (const [badName, badDescription] of [['', 'Valid'], ['Valid', ''], ['   ', 'Valid'], ['Valid', '   '], ['a'.repeat(51), 'Valid'], ['Valid', 'a'.repeat(151)]]) {
      type(name, badName);
      type(description, badDescription);
      await stable();
      expect(button(editForm(), 'OK').disabled).toBe(true);
      await submitForm();
      http.expectNone({ method: 'POST', url: URL });
    }
  });

  it('returns to the list and sends nothing when cancelled', async () => {
    await load();

    (host().querySelector('button[aria-label="New specialty"]') as HTMLElement).click();
    await stable();
    button(editForm(), 'cancel').click();
    await stable();

    expect(router.url).toBe('/pages/specialty');
    expect(editForm()).toBeNull();
  });

  it('asks for confirmation and sends nothing when delete is cancelled', async () => {
    await load();

    button(dataRows()[0] as HTMLElement, 'Delete').click();
    await stable();

    expect(overlay().textContent).toContain('Confirm delete');
    http.expectNone({ method: 'DELETE' });

    button(overlay().querySelector('mat-dialog-container') as HTMLElement, 'Cancel').click();
    await stable();

    http.expectNone({ method: 'DELETE' });
  });

  it('deletes only after confirming and refreshes the list', async () => {
    await load();

    button(dataRows()[0] as HTMLElement, 'Delete').click();
    await stable();
    button(overlay().querySelector('mat-dialog-container') as HTMLElement, 'Delete').click();
    await stable();

    http.expectOne({ method: 'DELETE', url: `${URL}/1` }).flush(null, { status: 204, statusText: 'No Content' });
    await stable();

    await load(rows().slice(1));
    expect(firstCells()).toEqual(['2', '3', '4']);
  });

  it('shows an error instead of failing when the list cannot be loaded', async () => {
    http.expectOne(URL).flush(null, { status: 500, statusText: 'Server Error' });
    await stable();

    expect(host().querySelector('[role="alert"]')?.textContent).toContain('could not be loaded');
    expect(dataRows().length).toBe(0);
  });
});

import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting, TestRequest } from '@angular/common/http/testing';
import { provideLocationMocks } from '@angular/common/testing';
import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MATERIAL_ANIMATIONS } from '@angular/material/core';
import { MatDialog } from '@angular/material/dialog';
import { provideRouter, Router, RouterOutlet } from '@angular/router';
import { routes } from '../../app.routes';
import { Medic } from '../../model/medic';
import { MedicForm } from '../forms/medic.form';

const URL = 'http://localhost:8080/v1/medics';
const SPECIALTIES_URL = 'http://localhost:8080/v1/specialties';
const PHOTO_URL = 'http://supabase.test/storage/v1/object/public/photos/medics/juan.png';

const juan = (): Medic => ({ idMedic: 1, idSpecialty: 2, primaryName: 'Juan', surname: 'Perez', cmpMedic: 'CMP-123', photo: PHOTO_URL });
const ana = (): Medic => ({ idMedic: 2, idSpecialty: 2, primaryName: 'Ana', surname: 'Diaz', cmpMedic: 'CMP-456', photo: undefined });

@Component({ imports: [RouterOutlet], template: '<router-outlet></router-outlet>' })
class TestHost {}

describe('Medic photo', () => {
  let fixture: ComponentFixture<TestHost>;
  let http: HttpTestingController;
  let dialog: MatDialog;
  let router: Router;

  const host = () => fixture.nativeElement as HTMLElement;
  const dialogElement = () => document.querySelector('.cdk-overlay-container mat-dialog-container') as HTMLElement;
  const button = (root: HTMLElement, text: string) =>
    Array.from(root.querySelectorAll('button')).find(b => b.textContent?.includes(text)) as HTMLButtonElement;
  const firstRow = () => host().querySelector('tr.mat-mdc-row') as HTMLElement;
  const textInputs = () => Array.from(dialogElement().querySelectorAll('input[matInput]')) as HTMLInputElement[];
  const medicForm = () => dialog.openDialogs[0].componentRef!.injector.get(MedicForm);
  const stable = async () => {
    // whenStable no sirve aqui: httpResource cuenta como tarea pendiente hasta que el test hace flush
    for (let pass = 0; pass < 2; pass++) {
      TestBed.tick();
      await new Promise(resolve => setTimeout(resolve));
    }
    TestBed.tick();
  };

  const openList = async (medics: Medic[] = [juan(), ana()]) => {
    await router.navigateByUrl('/pages/medic');
    await stable();
    http.expectOne(SPECIALTIES_URL).flush([{ idSpecialty: 2, nameSpecialty: 'Cardiology', descriptionSpecialty: 'Heart' }]);
    http.expectOne(URL).flush(medics);
    await stable();
  };

  const clickNew = async () => {
    (host().querySelector('button[aria-label="New medic"]') as HTMLElement).click();
    await stable();
  };

  const openNew = async () => {
    await openList();
    await clickNew();
  };

  const clickEdit = async () => {
    button(firstRow(), 'Edit').click();
    await stable();
    http.expectOne(`${URL}/1`).flush(juan());
    await stable();
  };

  const openEdit = async () => {
    await openList();
    await clickEdit();
  };

  const chooseFile = async (file: File) => {
    const input = dialogElement().querySelector('input[type=file]') as HTMLInputElement;
    Object.defineProperty(input, 'files', { value: [file], configurable: true });
    input.dispatchEvent(new Event('change', { bubbles: true }));
    await stable();
  };

  const submit = async () => {
    button(dialogElement(), 'OK').click();
    await stable();
  };

  const medicPart = async (request: TestRequest) => {
    const part = (request.request.body as FormData).get('medic') as Blob;
    expect(part.type).toBe('application/json');
    return JSON.parse(await new Promise<string>(resolve => {
      const reader = new FileReader();
      reader.onload = () => resolve(reader.result as string);
      reader.readAsText(part);
    })) as Medic;
  };

  const png = (size = 10, name = 'foto.png') => new File([new Uint8Array(size)], name, { type: 'image/png' });

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [TestHost],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter(routes),
        provideLocationMocks(),
        { provide: MATERIAL_ANIMATIONS, useValue: { animationsDisabled: true } }
      ]
    }).compileComponents();

    http = TestBed.inject(HttpTestingController);
    dialog = TestBed.inject(MatDialog);
    router = TestBed.inject(Router);
    fixture = TestBed.createComponent(TestHost);
  });

  afterEach(async () => {
    dialog.closeAll();
    await stable();
    http.verify();
  });

  it('renders the photo URL in the list and a placeholder when there is none', async () => {
    await openList();

    const rows = Array.from(host().querySelectorAll('tr.mat-mdc-row'));
    const image = rows[0].querySelector('img') as HTMLImageElement;
    expect(image.getAttribute('src')).toBe(PHOTO_URL);
    expect(image.getAttribute('alt')).toBe('Foto de Juan Perez');
    expect(rows[1].querySelector('img')).toBeNull();
    expect(rows[1].querySelector('mat-icon')?.textContent).toContain('person');
  });

  it('creates a medic sending the JSON part and the file, without a manual Content-Type', async () => {
    await openNew();
    medicForm().$model.set({ ...ana(), idMedic: null, photo: '' });
    await stable();
    const file = png();

    await chooseFile(file);
    await submit();

    const request = http.expectOne(URL);
    expect(request.request.method).toBe('POST');
    expect(request.request.headers.has('Content-Type')).toBe(false);
    expect((request.request.body as FormData).get('file')).toEqual(file);
    expect(await medicPart(request)).toMatchObject({ primaryName: 'Ana', photo: null });

    request.flush(null, { status: 201, statusText: 'Created' });
    await stable();
    expect(dialog.openDialogs.length).toBe(0);
    expect(document.querySelector('.mat-mdc-snack-bar-label')?.textContent).toContain('CREATED');
    http.expectOne(URL).flush([]);
    await stable();
  });

  it('creates a medic without a photo', async () => {
    await openNew();
    medicForm().$model.set({ ...ana(), idMedic: null, photo: '' });
    await stable();

    await submit();

    const request = http.expectOne(URL);
    expect(request.request.method).toBe('POST');
    expect((request.request.body as FormData).has('file')).toBe(false);
    expect(await medicPart(request)).toMatchObject({ primaryName: 'Ana', photo: null });

    request.flush(null, { status: 201, statusText: 'Created' });
    await stable();
    http.expectOne(URL).flush([]);
    await stable();
  });

  it('keeps the existing photo when editing without choosing a file', async () => {
    await openEdit();
    expect(dialogElement().querySelector('app-medic-edit img')?.getAttribute('src')).toBe(PHOTO_URL);

    await submit();

    const request = http.expectOne(`${URL}/1`);
    expect(request.request.method).toBe('PUT');
    expect((request.request.body as FormData).has('file')).toBe(false);
    expect((await medicPart(request)).photo).toBe(PHOTO_URL);

    request.flush(juan());
    await stable();
    http.expectOne(URL).flush([juan()]);
    await stable();
  });

  it('sends the chosen file when editing', async () => {
    await openEdit();
    const file = png(10, 'nueva.png');

    await chooseFile(file);
    expect(dialogElement().querySelector('.photo-field')?.textContent).toContain('nueva.png');
    await submit();

    const request = http.expectOne(`${URL}/1`);
    expect((request.request.body as FormData).get('file')).toEqual(file);
    request.flush(juan());
    await stable();
    http.expectOne(URL).flush([juan()]);
    await stable();
  });

  it('rejects a non-image file before sending it', async () => {
    await openEdit();

    await chooseFile(new File(['pdf'], 'cv.pdf', { type: 'application/pdf' }));

    expect(dialogElement().querySelector('app-medic-edit [role=alert]')?.textContent).toContain('JPEG, PNG, GIF o WEBP');
    await submit();
    const request = http.expectOne(`${URL}/1`);
    expect((request.request.body as FormData).has('file')).toBe(false);
    request.flush(juan());
    await stable();
    http.expectOne(URL).flush([juan()]);
    await stable();
  });

  it('accepts a file of exactly 2MB and rejects a larger one', async () => {
    await openEdit();

    await chooseFile(png(2 * 1024 * 1024));
    expect(dialogElement().querySelector('app-medic-edit [role=alert]')).toBeNull();

    await chooseFile(png(2 * 1024 * 1024 + 1));
    expect(dialogElement().querySelector('app-medic-edit [role=alert]')?.textContent).toContain('2MB');
  });

  it('stays on the form and shows the backend message when the request fails', async () => {
    await openEdit();

    await chooseFile(png());
    await submit();
    http.expectOne(`${URL}/1`).flush({ message: 'PHOTO UPLOAD FAILED' }, { status: 502, statusText: 'Bad Gateway' });
    await stable();

    expect(document.querySelector('.mat-mdc-snack-bar-label')?.textContent).toContain('PHOTO UPLOAD FAILED');
    expect(dialog.openDialogs.length).toBe(1);
    expect(textInputs()[1].value).toBe('Juan');
  });

  it('opens an empty dialog with the + button, using the stores of the list, without changing the URL', async () => {
    await openNew();

    expect(dialog.openDialogs.length).toBe(1);
    expect(dialogElement().querySelector('h2')?.textContent).toContain('New medic');
    expect(dialogElement().getAttribute('aria-labelledby')).toBe(dialogElement().querySelector('h2')?.id);
    expect(textInputs().map(input => input.value)).toEqual(['', '', '', '']);
    expect(button(dialogElement(), 'OK').disabled).toBe(true);
    expect(button(dialogElement(), 'OK').type).toBe('submit');
    expect(button(dialogElement(), 'cancel').type).toBe('button');
    expect(router.url).toBe('/pages/medic');
  });

  it('opens the dialog with Edit, requests the medic by id and preselects its specialty', async () => {
    await openEdit();

    expect(dialogElement().querySelector('h2')?.textContent).toContain('Edit medic');
    expect(textInputs().map(input => input.value)).toEqual(['1', 'Juan', 'Perez', 'CMP-123']);
    expect(dialogElement().querySelector('.mat-mdc-select-value-text')?.textContent).toContain('Cardiology');
    expect(router.url).toBe('/pages/medic');
  });

  it('does not send the name of the specialty column in the payload', async () => {
    await openEdit();

    await submit();

    const request = http.expectOne(`${URL}/1`);
    expect(await medicPart(request)).toEqual(juan());
    request.flush(juan());
    await stable();
    http.expectOne(URL).flush([juan()]);
    await stable();
  });

  it('closes the dialog, reloads the list and notifies after a successful save', async () => {
    await openEdit();

    await submit();
    http.expectOne(`${URL}/1`).flush(juan());
    await stable();

    expect(dialog.openDialogs.length).toBe(0);
    expect(document.querySelector('.mat-mdc-snack-bar-label')?.textContent).toContain('UPDATED');
    http.expectOne(URL).flush([juan()]);
    await stable();
    expect(router.url).toBe('/pages/medic');
  });

  it('closes the dialog with cancel, sending nothing', async () => {
    await openNew();

    button(dialogElement(), 'cancel').click();
    await stable();

    expect(dialog.openDialogs.length).toBe(0);
    expect(document.querySelector('mat-dialog-container')).toBeNull();
    http.expectNone(URL);
  });

  it('closes the dialog with a backdrop click, sending nothing', async () => {
    await openNew();

    (document.querySelector('.cdk-overlay-backdrop') as HTMLElement).click();
    await stable();

    expect(dialog.openDialogs.length).toBe(0);
    http.expectNone(URL);
  });

  it('closes the dialog with Escape, sending nothing', async () => {
    await openNew();

    document.body.dispatchEvent(new KeyboardEvent('keydown', { keyCode: 27, bubbles: true }));
    await stable();

    expect(dialog.openDialogs.length).toBe(0);
    http.expectNone(URL);
  });

  it('keeps no values or file when the dialog is opened again', async () => {
    await openEdit();
    await chooseFile(png(10, 'nueva.png'));

    button(dialogElement(), 'cancel').click();
    await stable();
    await clickNew();

    expect(textInputs().map(input => input.value)).toEqual(['', '', '', '']);
    expect(medicForm().$file()).toBeNull();
    expect(dialogElement().querySelector('.photo-field')?.textContent).not.toContain('nueva.png');
  });

  it('no longer has the new and edit/:id routes', async () => {
    await openList();

    await expect(router.navigateByUrl('/pages/medic/new')).rejects.toThrow();
    await expect(router.navigateByUrl('/pages/medic/edit/1')).rejects.toThrow();
  });
});

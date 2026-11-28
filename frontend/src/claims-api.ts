import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

export type Role = 'claimant' | 'officer';
export type ClaimType = 'MOTOR' | 'PROPERTY';
export type Decision = 'APPROVED' | 'REJECTED';
export type Status = 'SUBMITTED' | 'IN_REVIEW' | 'NEEDS_INFO' | Decision;
export interface Credentials { role: Role; username: string; password: string }
export interface Incident { type: ClaimType; incidentDate: string; description: string }
export interface Claim extends Incident {
  id: string;
  status: Status;
  officer: string | null;
  informationRequest: string | null;
  informationResponse: string | null;
  decisionReason: string | null;
}

@Injectable({ providedIn: 'root' })
export class ClaimsApi {
  private readonly http = inject(HttpClient);
  private readonly base = '/api/claims';

  list(session: Credentials, path: 'mine' | 'queue' | 'assigned') {
    return this.get<Claim[]>(session, '/' + path);
  }

  detail(session: Credentials, id: string) {
    return this.get<Claim>(session, '/' + id);
  }

  submit(session: Credentials, incident: Incident) {
    return this.post(session, '', incident);
  }

  pickup(session: Credentials, id: string) {
    return this.post(session, '/' + id + '/pickup', null);
  }

  message(session: Credentials, id: string, action: 'request-info' | 'respond', message: string) {
    return this.post(session, '/' + id + '/' + action, { message });
  }

  decide(session: Credentials, id: string, outcome: Decision, reason: string) {
    return this.post(session, '/' + id + '/decision', { outcome, reason });
  }

  private get<T>(session: Credentials, path: string) {
    return firstValueFrom(this.http.get<T>(this.base + path, this.options(session)));
  }

  private post(session: Credentials, path: string, body: object | null) {
    return firstValueFrom(this.http.post<Claim>(this.base + path, body, this.options(session)));
  }

  private options(session: Credentials) {
    const bytes = new TextEncoder().encode(session.username + ':' + session.password);
    return { headers: { Authorization: 'Basic ' + btoa(String.fromCharCode(...bytes)) } };
  }
}

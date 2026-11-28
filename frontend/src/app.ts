import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Claim, ClaimsApi, Credentials, Decision, Incident, Role, Status } from './claims-api';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './app.html'
})
export class AppComponent {
  private readonly api = inject(ClaimsApi);
  readonly labels: Record<Status, string> = {
    SUBMITTED: 'Submitted', IN_REVIEW: 'In review', NEEDS_INFO: 'Waiting for information',
    APPROVED: 'Approved', REJECTED: 'Rejected'
  };
  login: Credentials = { role: 'claimant', username: '', password: '' };
  session: Credentials | null = null;
  mine: Claim[] = [];
  queue: Claim[] = [];
  assigned: Claim[] = [];
  selected: Claim | null = null;
  incident: Incident = { type: 'MOTOR', incidentDate: '', description: '' };
  message = '';
  reason = '';
  decision: Decision = 'APPROVED';
  busy = false;
  error = '';
  notice = '';

  async signIn() {
    const session = { ...this.login, username: this.login.username.trim() };
    if (!session.username || !session.password) return;
    await this.run(async () => {
      await this.loadLists(session);
      this.session = session;
      this.login.password = '';
    });
  }

  signOut() {
    this.session = null;
    this.mine = [];
    this.queue = [];
    this.assigned = [];
    this.selected = null;
    this.incident = { type: 'MOTOR', incidentDate: '', description: '' };
    this.clearAction();
    this.error = '';
    this.notice = '';
  }

  chooseDemo(role: Role) {
    this.login = { role, username: role, password: 'demo123' };
  }

  refresh(session: Credentials) {
    return this.run(async () => {
      await this.loadLists(session);
      if (this.selected) this.selected = await this.api.detail(session, this.selected.id);
    });
  }

  open(session: Credentials, claim: Claim) {
    return this.run(async () => {
      this.selected = await this.api.detail(session, claim.id);
      this.clearAction();
    });
  }

  submit(session: Credentials) {
    return this.run(async () => {
      const claim = await this.api.submit(session, { ...this.incident, description: this.incident.description.trim() });
      this.incident = { type: 'MOTOR', incidentDate: '', description: '' };
      await this.afterChange(session, claim, 'Claim submitted.');
    });
  }

  pickup(session: Credentials, claim: Claim) {
    return this.run(async () => {
      const updated = await this.api.pickup(session, claim.id);
      await this.afterChange(session, updated, 'Claim assigned to you.');
    });
  }

  sendMessage(session: Credentials, claim: Claim, action: 'request-info' | 'respond') {
    return this.run(async () => {
      const updated = await this.api.message(session, claim.id, action, this.message.trim());
      await this.afterChange(session, updated, 'Information saved.');
    });
  }

  recordDecision(session: Credentials, claim: Claim) {
    return this.run(async () => {
      const updated = await this.api.decide(session, claim.id, this.decision, this.reason.trim());
      await this.afterChange(session, updated, 'Decision recorded.');
    });
  }

  private async afterChange(session: Credentials, claim: Claim, notice: string) {
    this.selected = claim;
    this.clearAction();
    this.notice = notice;
    await this.loadLists(session);
  }

  private clearAction() {
    this.message = '';
    this.reason = '';
    this.decision = 'APPROVED';
  }

  private async loadLists(session: Credentials) {
    if (session.role === 'claimant') {
      this.mine = await this.api.list(session, 'mine');
    } else {
      [this.queue, this.assigned] = await Promise.all([
        this.api.list(session, 'queue'), this.api.list(session, 'assigned')
      ]);
    }
  }

  private async run(action: () => Promise<void>) {
    if (this.busy) return;
    this.busy = true;
    this.error = '';
    this.notice = '';
    try {
      await action();
    } catch (error) {
      this.error = this.describeError(error);
    } finally {
      this.busy = false;
    }
  }

  private describeError(error: unknown): string {
    if (!(error instanceof HttpErrorResponse)) return 'The request could not be completed.';
    switch (error.status) {
      case 401: return 'Check your username and password.';
      case 403: return 'This account does not have access to this workspace or action.';
      case 404: return 'This claim is no longer available to this account. Refresh your workspace.';
      case 409: return 'The claim has changed. Refresh the workspace before trying again.';
      case 400: return 'Check the required fields and use a date that is today or earlier.';
      case 0:
      case 502:
      case 504: return 'Cannot reach the claims API. Check that Spring Boot is running on port 8080.';
      default: return 'The claims API could not complete the request. Check the Spring Boot console.';
    }
  }
}

import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ProgramService } from '../../../core/services/program.service';
import { Program } from '../../../core/models/program.model';

@Component({
  selector: 'app-admin-programs',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './admin-programs.component.html',
  styleUrl: './admin-programs.component.scss'
})
export class AdminProgramsComponent implements OnInit {
  programs: Program[] = [];
  isLoading = true;
  statusMessage = '';
  errorMessage = '';

  newProgram = {
    title: '',
    category: 'JOB_SWITCH',
    description: '',
    price: 4999,
    currency: 'INR',
    durationInWeeks: 8,
    directEnrollmentEnabled: true,
    published: true
  };

  constructor(private programService: ProgramService) {}

  ngOnInit(): void {
    this.loadPrograms();
  }

  loadPrograms(): void {
    this.isLoading = true;
    this.programService.getAllAdminPrograms().subscribe({
      next: (list) => {
        this.programs = list;
        this.isLoading = false;
      },
      error: (err) => {
        this.errorMessage = err?.error?.message || 'Unable to load admin programs (Admin role required).';
        this.isLoading = false;
      }
    });
  }

  createProgram(): void {
    if (!this.newProgram.title.trim()) {
      this.errorMessage = 'Program title is required.';
      return;
    }
    this.errorMessage = '';
    this.statusMessage = '';
    this.programService.createProgram({
      ...this.newProgram,
      deliverables: '[]',
      faqs: '[]'
    }).subscribe({
      next: () => {
        this.statusMessage = 'Program created successfully.';
        this.newProgram.title = '';
        this.newProgram.description = '';
        this.loadPrograms();
      },
      error: (err) => {
        this.errorMessage = err?.error?.message || 'Failed to create program.';
      }
    });
  }

  togglePublish(id: number): void {
    this.programService.togglePublishStatus(id).subscribe({
      next: () => {
        this.statusMessage = `Toggled publish status for program #${id}.`;
        this.loadPrograms();
      },
      error: (err) => {
        this.errorMessage = err?.error?.message || 'Failed to update publish status.';
      }
    });
  }

  deleteProgram(id: number): void {
    this.programService.deleteProgram(id).subscribe({
      next: () => {
        this.statusMessage = `Deleted program #${id}.`;
        this.loadPrograms();
      },
      error: (err) => {
        this.errorMessage = err?.error?.message || 'Failed to delete program.';
      }
    });
  }
}

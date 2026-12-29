package com.gina.job_application_manager.service;

import com.gina.job_application_manager.dto.request.JobApplicationRequest;
import com.gina.job_application_manager.dto.request.JobApplicationUpdateRequest;
import com.gina.job_application_manager.dto.response.JobApplicationResponse;
import com.gina.job_application_manager.entity.JobApplication;
import com.gina.job_application_manager.exception.ResourceNotFoundException;
import com.gina.job_application_manager.mapper.JobApplicationMapper;
import com.gina.job_application_manager.repository.JobApplicationRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;


@Slf4j
@Service
public class JobApplicationService {
    private final JobApplicationRepository jobApplicationRepository;
    private final JobApplicationMapper jobApplicationMapper;

    public JobApplicationService(JobApplicationRepository jobApplicationRepository, JobApplicationMapper jobApplicationMapper) {
        this.jobApplicationRepository = jobApplicationRepository;
        this.jobApplicationMapper = jobApplicationMapper;
    }

    @Transactional
    public JobApplicationResponse createJobApplication(JobApplicationRequest request) {
        JobApplication jobApplication = JobApplication.create(
                request.companyName(),
                request.roleTitle(),
                request.source(),
                request.appliedOn(),
                request.notes()
        );

        JobApplication createdJobApplication = jobApplicationRepository.save(jobApplication);
        log.info("Job application has been created: {}", createdJobApplication.getId());

        return jobApplicationMapper.toResponse(createdJobApplication);
    }

    @Transactional(readOnly = true)
     public JobApplicationResponse getJobApplicationById(Long id) {
        JobApplication jobApplication = jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job Application", id));
        return jobApplicationMapper.toResponse(jobApplication);
     }

    @Transactional(readOnly = true)
    public List<JobApplicationResponse> getAllJobApplications() {
        return jobApplicationRepository
                .findAll().stream().map(jobApplicationMapper::toResponse).toList();

    }

    @Transactional
    public JobApplicationResponse updateJobApplication(Long id, JobApplicationUpdateRequest request) {
        JobApplication jobApplication = jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job Application", id));
        jobApplicationMapper.updateEntityFromRequest(request, jobApplication);
        log.info("Job Application has been updated: {}", jobApplication.getId());

        return jobApplicationMapper.toResponse(jobApplication);
    }

    @Transactional
    public void deleteJobApplicationById(Long id) {
        if (!jobApplicationRepository.existsById(id)) {
            throw new ResourceNotFoundException("Job Application", id);
        }
        jobApplicationRepository.deleteById(id);
        log.info("Job Application has been deleted: {}", id);
    }
}

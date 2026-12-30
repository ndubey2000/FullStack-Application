package com.admitflow.Institute.Controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.admitflow.Common.ApiResponse;
import com.admitflow.Institute.DTO.InstitutionOption;
import com.admitflow.Institute.Service.InstitutionService;

@RestController 
@RequestMapping("/api/v1/public")
public class InstitutePublicController {
    public final InstitutionService institutionService;
    @Autowired 
    public InstitutePublicController(InstitutionService institutionService){
        this.institutionService=institutionService;
    }
    @GetMapping("/institutions")
    public ResponseEntity<ApiResponse<List<InstitutionOption>>> fetchAll(){
        List<InstitutionOption> items = institutionService.findAll()
                .stream()
                .map(InstitutionOption::from)
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(items));
    }
}

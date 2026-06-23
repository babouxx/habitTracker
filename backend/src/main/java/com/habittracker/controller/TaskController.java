package com.habittracker.controller;

import com.habittracker.model.*;
import com.habittracker.repository.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import org.springframework.beans.factory.annotation.Autowired;
import java.util.*;
import java.time.LocalDate;

@RestController
@RequestMapping("/api")
public class TaskController {

    @Autowired
    private ListRepository listRepo;
    @Autowired
    private TaskRepository taskRepo;
    @Autowired
    private OccurrenceRepository occRepo;

    @GetMapping("/lists")
    public List<ListEntity> getLists(){ return listRepo.findAll(); }

    @PostMapping("/lists")
    public ListEntity createList(@RequestBody ListEntity l){ return listRepo.save(l); }

    @GetMapping("/tasks")
    public List<Task> getTasks(){ return taskRepo.findAll(); }

    @PostMapping("/tasks")
    public Task createTask(@RequestBody Task t){ return taskRepo.save(t); }

    @GetMapping("/occurrences/{date}")
    public List<Occurrence> getOccurrences(@PathVariable String date){
        LocalDate d = LocalDate.parse(date);
        return occRepo.findByDate(d);
    }

    // Simple score endpoint per spec §4
    @GetMapping("/score/{date}")
    public Map<String,Object> scoreForDate(@PathVariable String date){
        LocalDate d = LocalDate.parse(date);
        List<Occurrence> occs = occRepo.findByDate(d);
        Map<String,Object> res = new HashMap<>();
        if(occs.isEmpty()){
            res.put("count",0);
            res.put("score_obj",null);
            return res;
        }
        double sum=0;
        for(Occurrence o:occs){
            // if no subtasks info: 1 for true, 0 for false
            double s = o.isStatut() ? 1.0 : 0.0;
            if(o.getSousTachesCompletees()!=null){
                // no total available in occurrence model here; assume snapshot is full -> use provided value as 0/1
                s = o.getSousTachesCompletees();
            }
            sum += s;
        }
        res.put("count",occs.size());
        res.put("score_obj", sum / occs.size());
        return res;
    }
}

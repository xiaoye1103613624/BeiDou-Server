package org.gms.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;
import org.gms.constants.api.ApiConstant;
import org.gms.model.dto.*;
import org.gms.service.FileTreeService;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.util.*;

@RestController
@AllArgsConstructor
@RequestMapping("/file")
public class FileController {
    private final FileTreeService fileTreeService;

    @Tag(name = "/file/" + ApiConstant.LATEST)
    @Operation(summary = "读取文件")
    @PostMapping("/" + ApiConstant.LATEST + "/tree/read")
    public ResultBody<String> treeRead(@RequestBody SubmitBody<FileReadDTO> request) {
        return ResultBody.success(request, fileTreeService.readFile(request.getData().getCurrentKey(), request.getData().getTitle()));
    }

    @Tag(name = "/file/" + ApiConstant.LATEST)
    @Operation(summary = "写入文件（带 expectedHash 乐观锁；失败自动从备份回滚）")
    @PostMapping("/" + ApiConstant.LATEST + "/tree/write")
    public ResultBody<String> treeWrite(@RequestBody SubmitBody<FileWriteDTO> request) {
        FileWriteDTO d = request.getData();
        fileTreeService.writeFile(d.getCurrentKey(), d.getTitle(), d.getContent(), d.getExpectedHash());
        return ResultBody.success(request,"写入成功");
    }

    @Tag(name = "/file/" + ApiConstant.LATEST)
    @Operation(summary = "读取文件当前 hash（供乐观锁回填）")
    @PostMapping("/" + ApiConstant.LATEST + "/tree/hash")
    public ResultBody<String> treeHash(@RequestBody SubmitBody<FileReadDTO> request) {
        File file = fileTreeService.resolveByTreeKey(request.getData().getCurrentKey());
        String hash = org.gms.service.ScriptDeployService.hashOf(file.toPath());
        return ResultBody.success(request, hash);
    }

    @Tag(name = "/file/" + ApiConstant.LATEST)
    @Operation(summary = "读取文件树")
    @PostMapping("/" + ApiConstant.LATEST + "/tree")
    public ResultBody<List<FileTreeNodeDTO>> tree(@RequestBody SubmitBody<FileTreeDTO> request) {
        return ResultBody.success(request, fileTreeService.tree(request.getData().getCurrentKey()));
    }

}

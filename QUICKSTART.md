# Quick Start Guide

Get the PDF Converter running in 5 minutes!

## Prerequisites Check

```bash
# Check Java version (need 17+)
java -version

# Check Gradle version (need 8.14+)
gradle --version
```

## Step 1: Build the Project

```bash
cd /Users/rahulmaurya/xmlToPdf
./gradlew clean build
```

Expected output:
```
BUILD SUCCESSFUL in 30s
```

## Step 2: Run the Application

```bash
./gradlew bootRun
```

Wait for:
```
Started Application in X seconds
```

The API is now running at: **http://localhost:8080**

## Step 3: Test with Sample Files

### Option A: Using cURL (Recommended)

**Convert XML to PDF:**
```bash
curl -X POST http://localhost:8080/api/convert \
  -F "file=@samples/input/sample.xml" \
  -o samples/output/sample-xml.pdf
```

**Convert Text to PDF:**
```bash
curl -X POST http://localhost:8080/api/convert \
  -F "file=@samples/input/sample.txt" \
  -o samples/output/sample-text.pdf
```

**Convert TIFF to PDF:**
```bash
curl -X POST http://localhost:8080/api/convert \
  -F "file=@samples/input/sample.tiff" \
  -o samples/output/sample-tiff.pdf
```

### Option B: Using CLI Mode

Stop the server (Ctrl+C) and run:

```bash
./gradlew bootRun --args="convert --input=samples/input/sample.xml --output=samples/output/output.pdf"
```

### Option C: Using Postman

1. Import the Postman collection from README.md
2. Select "Convert File Sync"
3. Choose a file from `samples/input/`
4. Click "Send"
5. Save the response as PDF

## Step 4: Check Results

```bash
# List generated PDFs
ls -lh samples/output/

# Open a PDF (macOS)
open samples/output/sample-xml.pdf

# Open a PDF (Linux)
xdg-open samples/output/sample-xml.pdf

# Open a PDF (Windows)
start samples/output/sample-xml.pdf
```

## Step 5: Try Async Conversion

```bash
# Submit job
JOB_ID=$(curl -X POST http://localhost:8080/api/convert \
  -F "file=@samples/input/sample.xml" \
  -F "async=true" \
  | jq -r '.jobId')

echo "Job ID: $JOB_ID"

# Check status
curl http://localhost:8080/api/convert/$JOB_ID/status | jq

# Download when complete
curl http://localhost:8080/api/convert/$JOB_ID/download -o output.pdf
```

## Troubleshooting

### Port 8080 already in use
Change port in `src/main/resources/application.yml`:
```yaml
server:
  port: 8081
```

### Out of memory
Increase heap size:
```bash
export JAVA_OPTS="-Xmx4g"
./gradlew bootRun
```

### Build fails
Clean and rebuild:
```bash
./gradlew clean
./gradlew build --refresh-dependencies
```

## Next Steps

- Read [README.md](README.md) for full documentation
- Check [TASKMASTER.md](TASKMASTER.md) for planned features
- Review configuration in `src/main/resources/application.yml`
- Explore the API: http://localhost:8080/api/convert/health

## Common Use Cases

### Convert with Compression

```bash
curl -X POST http://localhost:8080/api/convert \
  -F "file=@large-file.xml" \
  -F "compress=true" \
  -o compressed-output.pdf
```

### Batch Convert Multiple Files

```bash
for file in samples/input/*; do
    filename=$(basename "$file")
    curl -X POST http://localhost:8080/api/convert \
      -F "file=@$file" \
      -o "samples/output/${filename%.*}.pdf"
done
```

### Monitor Conversion Progress

```bash
# Terminal 1: Start conversion
curl -X POST http://localhost:8080/api/convert \
  -F "file=@large-file.xml" \
  -F "async=true"

# Terminal 2: Watch status
watch -n 1 'curl -s http://localhost:8080/api/convert/JOB_ID/status | jq'
```

## Performance Tips

1. **Large Files**: Use async mode (`async=true`)
2. **Multiple Files**: Process in parallel with separate requests
3. **Compression**: Enable only for large files (reduces size by 30-50%)
4. **Memory**: Allocate sufficient heap for large conversions

## Getting Help

- Check logs: Application prints detailed logs to console
- Enable debug mode: Set logging level to DEBUG in application.yml
- Check TROUBLESHOOTING section in README.md

---

**You're ready to go! 🚀**

For detailed API documentation, see [README.md](README.md)

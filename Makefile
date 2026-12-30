JAVAC := javac
JAVA := java
OUT := out
SRC := $(shell find src -name '*.java')
TEST_SRC := $(shell find tests -name '*.java')

.PHONY: build test run serve clean

build:
	mkdir -p $(OUT)
	$(JAVAC) --release 21 -encoding UTF-8 -d $(OUT) $(SRC)

test: build
	$(JAVAC) --release 21 -encoding UTF-8 -cp $(OUT) -d $(OUT) $(TEST_SRC)
	$(JAVA) -cp $(OUT) com.morgado.nfe.ConciliadorTest

run: build
	$(JAVA) -cp $(OUT) com.morgado.nfe.Main

serve: build
	$(JAVA) -cp $(OUT) com.morgado.nfe.Main --serve 8080

clean:
	rm -rf $(OUT)

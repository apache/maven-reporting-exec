/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

File markers = new File(basedir, 'target/fork-markers.txt')
assert markers.exists()

List<String> lines = markers.readLines().collect { it.trim() }.findAll { it }

// The main 'clean test' build runs each phase once; report preparation must not fork them again.
assert lines.count('generate-sources') == 1
assert lines.count('generate-test-sources') == 1
assert lines.count('test') == 1

return true

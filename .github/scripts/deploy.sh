#!/usr/bin/env bash
# deploy.sh release [vX.Y.Z]  - gắn tag cho commit hiện tại rồi đưa lên nhánh production
# deploy.sh rollback vX.Y.Z   - đưa code của một tag cũ lên lại nhánh production
# Render và Vercel tự deploy khi nhánh production có commit mới.
set -euo pipefail

mode=$1
version=${2:-}
fail() { echo "::error::$1"; exit 1; }

git fetch -q --tags origin
if [ "$mode" = release ] && [ -z "$version" ]; then
  latest=$(git tag -l 'v[0-9]*.[0-9]*.[0-9]*' --sort=-v:refname | head -n 1)
  if [ -z "$latest" ]; then version=v1.0.0; else version="${latest%.*}.$((${latest##*.} + 1))"; fi
fi
[[ $version =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]] || fail "Phiên bản phải có dạng v1.2.3"

exists=$(git tag -l "$version")
if [ "$mode" = release ]; then
  [ -z "$exists" ] || fail "$version đã có rồi, hãy chọn số khác"
  target=HEAD
else
  [ -n "$exists" ] || fail "Không có $version. Các bản đang có: $(git tag -l 'v*' --sort=-v:refname | head -n 10 | xargs)"
  target=$version
fi

# Bỏ .github khỏi nhánh production: GITHUB_TOKEN không được phép đẩy file workflow
index=$(mktemp -u)
export GIT_INDEX_FILE=$index
git read-tree "$target"
git rm -r -q -f --cached --ignore-unmatch .github
tree=$(git write-tree)
unset GIT_INDEX_FILE
rm -f "$index"

# Luôn thêm commit mới, kể cả khi lùi bản, nên không cần force push và giữ được lịch sử deploy
parent=$(git ls-remote origin refs/heads/production | cut -f1)
if [ -n "$parent" ]; then git fetch -q origin production; fi
export GIT_AUTHOR_NAME=github-actions GIT_AUTHOR_EMAIL=github-actions@users.noreply.github.com
export GIT_COMMITTER_NAME=$GIT_AUTHOR_NAME GIT_COMMITTER_EMAIL=$GIT_AUTHOR_EMAIL
commit=$(git commit-tree "$tree" ${parent:+-p "$parent"} -m "$mode $version")

refs=("$commit:refs/heads/production")
if [ "$mode" = release ]; then
  git tag "$version" HEAD
  refs+=("refs/tags/$version")
fi
git push -q --atomic origin "${refs[@]}"

# Render chỉ build lại khi backend đổi, nên bản backend đang chạy ứng với commit này
backend=$(git log -1 --format=%H "$commit" -- backend)
echo "backend_commit=$backend" >> "${GITHUB_OUTPUT:-/dev/stdout}"
echo "Đã đưa **$version** lên production ($mode)." | tee -a "${GITHUB_STEP_SUMMARY:-/dev/null}"
